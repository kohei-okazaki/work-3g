# Thymeleaf 画面の段階移行設計

## ビルドと配置

ha-dashboard 内に資産の編集元をまとめ、Spring Boot が HTML とビルド済み資産を同じオリジンで配信する。[#1352 の開発手順](../../../../ha-dashboard/README.md#フロントエンドの開発) を参照する。

```text
ha-dashboard/
  package.json, package-lock.json, vite.config.ts, tsconfig.json
  frontend/
    build/                 # manifest から資材の参照を組み立てる処理とテスト
    styles/                # 現行の共通 CSS。新レイアウトのスタイルは #1353 で追加
    entries/               # 共通入口と画面別入口（login, top, reference 等）
    components/            # メニュー、モーダル、進捗、グラフの初期化
  src/main/resources/
    templates/layout/      # レイアウトと共通 Thymeleaf Fragment
    templates/             # 現行の機能別ディレクトリ・ビュー名を維持
    static/                # 移行期間は従来の資産を配信
  target/generated-resources/dashboard/   # Vite 出力（Git 管理外）
    static/assets/         # ハッシュ付き JS・CSS・画像
    META-INF/dashboard/    # バックエンドで使用する manifest の配置先
    templates/layout/      # 入口ごとの参照を持つ assets.html
  e2e/                     # #1359 の Playwright シナリオ
```

- npm ci と Vite ビルドを Maven の資産コピーより先に実行し、生成リソースのルートを JAR に含める。manifest の論理入口から JS と依存 CSS を引く共通の仕組みをレイアウトで使い、context path を考慮して /static/assets/ に解決する。入口の欠落はビルド検証で検知する。開発時は watch で同じ生成先に出し、Maven 実行・Compose の bind mount からも読み込めることを確認する。[Vite のバックエンド連携](https://vite.dev/guide/backend-integration)
- #1352 では [共通入口](../../../../ha-dashboard/frontend/entries/common.ts) が現行の forms.js と mobile.css をまとめる。[Vite 設定](../../../../ha-dashboard/vite.config.ts) でビルド中に manifest を読み、入口と静的 import の CSS を重複なく列挙してから入口の module script を出力する。生成したフラグメントも既存の CSP 規約テストで検査する。
- 配布用 Docker は Node ステージでビルドし、生成物を Maven ステージへ渡す。Compose は開発ステージで Maven から npm を実行する。ローカル・CI・Docker は同じ npm scripts と lockfile を使い、同一ビルド内の二重生成を避ける。クリーンな Maven package、Compose 起動、最終 JRE イメージの3入口で、manifest・参照先と HTTP 200 を照合する。
- 移行中は現行 layout と新 layout の入口を分ける。各ビューが使う layout を切り替え、未移行画面には従来の Bootstrap、移行済み画面には Tailwind を配信する。Tailwind のベーススタイルを旧画面に流さない。新画面でまだ必要なプラグインのみ明示し、DOM ひとつに対するイベント登録元をひとつにする。ログイン先行時も認証済み共通ヘッダーを使う旧画面を検証する。

## UI 部品とライブラリの責務

| 部品 | サーバーから受け取るもの | ブラウザーの担当と回帰観点 |
| --- | --- | --- |
| ヘッダー・フッター・パンくず | 現行セッションの表示条件、現在項目とリンク一覧、POST ログアウトフォーム | 既存 layout を再利用。Alpine.js は局所的な開閉状態だけを保持。メニュー名、キーボード操作、aria-expanded、現在位置、ログアウトの送信を確認。 |
| ボタン・カード・アラート・ローディング | 文言、リンク先または submit、状態、メッセージ | Tailwind の外観・フォーカスを統一。遷移はリンク、更新はフォーム。入力中・送信中を区別し、失敗や履歴復帰時に再操作できるようにする。 |
| 入力行・エラー・進捗 | id、label、補助文、必須、単位、BindingResult | th:field・th:errors を維持。日付は type=date の送信値、候補とパスワード切替は TS、進捗は CSS と入力イベントで表現。空欄に戻す・貼り付け・リセット・再表示を試す。 |
| 一覧・ページャー・ダウンロード | サーバーの並び順、件数、ページ、リンク、出力条件 | 表見出しと横スクロール、ページ移動、本人の検索全件と登録1件の出力を確認。CSV/Excel ボタンは既存 GET を使う。 |
| モーダル・開閉パネル | タイトル、説明本文と一意の id | 共通3種と計算2種を同じ構造にする。開閉、Escape、フォーカス復帰を確認。お知らせの開閉も同じキーボード規約に従う。 |
| グラフ | ラベル・体重・BMI・標準体重の配列 | Chart.js 4系を必要な2画面で読み、初期化・破棄を共通化。TOP の最新10件、照会の表示ページのデータを照合。0件、1件、画面幅切替、表またはテキストによる代替表示を確認。 |
| アイコン | 操作の名前・リンク先 | Lucide の使用分をバンドル。装飾と操作名を区別し、画像だけのリンクにも読み上げ名を用意する。 |

TypeScript はフォーム補助、DOM イベントとデータの受け渡しを担当する。Alpine.js はメニューやモーダル等の状態に限り、#1302 と合わせて厳格な CSP で動く初期化方式を選ぶ。画面固有の振る舞いを共通入口に詰め込まない。

各画面を切り替える前に、同一オリジンの Vite 本番生成物で CSP を検証する。Tailwind CSS と採用時の daisyUI は外部 CSS にビルドし、Alpine.js は CSP 対応ビルドで初期化する。Lucide は使用するアイコンをバンドルする。htmx 採用時は評価式・スクリプト付き断片を使わず、同一オリジンの更新にセッションの CSRF ヘッダーを送る。Motion 採用時はインライン style 要素を挿入する機能を事前検証する。各移行の受入は Report-Only と強制の両方で行い、グラフ、モーダル、フォーム、ログアウトを操作する。違反はブラウザー内で確認し、回復URLや健康情報を含むレポートを収集しない。[Alpine.js の CSP 対応ビルド](https://alpinejs.dev/advanced/csp)・[Vite のバックエンド連携](https://vite.dev/guide/backend-integration)

| 任意ライブラリ | #1351 の採否方針と判断理由 |
| --- | --- |
| daisyUI | 初期案は見送り。カード・入力・アラートの再利用は Thymeleaf Fragment と Tailwind で賄える。追加するとテーマやコンポーネントクラスの更新・既存 CSS との共存確認が増える。#1353 のログイン試作で共通部品の重複、テーマ上書き量、フォーカス表示を比較し、保守量が減る場合に採用を確定する。[公式導入手順](https://daisyui.com/docs/install/) |
| htmx | 現行は結果を含む HTML 全体への遷移とファイル取得で完結するため見送り。部分 HTML の契約、履歴、セッション失効、エラー時の差し替えテストが増える。将来、再読み込みを避ける明確な画面要件ができた時点で再評価する。[公式ドキュメント](https://htmx.org/docs/) |
| Motion | 見送り。現在のスクロール・開閉・進捗は CSS と標準 DOM で足りる。追加ライブラリの転送とアニメーションのライフサイクル管理を避け、prefers-reduced-motion に対応する。複数要素の同期など具体的な要件が出れば再評価する。[公式ドキュメント](https://motion.dev/docs/quick-start) |

## 画面の切替順序

各行は入力から結果・戻りまでを一緒に移す。#1354 がテンプレートの所有者、#1355 が UI 動作、#1356 がグラフ・入力補助・アイコンの所有者。後二者の代替動作が必要な画面は、それが検証できた時点で新 layout に切り替える。

| 順 | 対象 | 切替条件 |
| --- | --- | --- |
| 1 | login/index と公開状態の共通 layout | #1353 の試作。成功・失敗・登録・回復への遷移、旧画面との CSS 分離が成立。 |
| 2 | error/index、news/list、inquiry の3画面 | 共通エラー・開閉・入力と確認の部品を先行適用。本文表示と受付エラーを再確認。 |
| 3 | accountregist・accountrecovery・accountsetting 各3画面 | メール候補、パスワード表示、確認→戻る、回復リンク・拒否・完了後の再ログインを確認。 |
| 4 | healthinfo、healthinfofile 各3画面 | HTML 制約・進捗、multipart、重複確定防止、登録後の CSV/Excel を確認。 |
| 5 | caloriecalc/index、breathingcapacity/index と結果・説明部品 | 画面内結果、進捗、モーダル、既存の数値と単位を確認。 |
| 6 | login/top、healthinforeference/index・detail と一覧部品 | Chart.js 4系と表の一致、データなし・複数件、ページング、本人所有、両形式の出力。最後に認証済みの全導線を通す。 |

## 削除と切り戻し

#1357 は全画面の切替後に実施する。Bootstrap → modal / collapse / grid、jQuery → 全プラグインと自作 JS、Font Awesome → CSS・疑似要素・CDN、datepicker → CSS の画像参照を逆引きし、利用元が消えたものから除去する。未参照の reboot、map、手管理の min ファイルも候補。Mailcheck の機能、他モジュール、動的 URL、JAR 内容、ブラウザーの Network を確認してから削除する。最後に旧 layout と旧資産の読込経路を外す。

移行中の不具合は、その画面と部品の変更をまとめて直前の layout・入口へ戻す。資産削除後は、動作確認済みのテンプレート・JAR・資産が揃ったイメージを一組で戻す。配布前に直前イメージの digest を控える。現在の CD は可変の :dev を参照するため、単に同じタスク定義で再起動しても以前の内容を保証できない。復旧時は承認を受けて既知の digest のイメージを配布し、ログイン、登録、照会と静的資産取得を再確認する。DB 移行は伴わない。
