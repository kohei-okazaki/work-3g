# 対応状況と後続 Issue の検証

## #1351 の完了確認

- [x] AC-01・02 — 26ビューと11部品を Controller・テンプレート・配布資産に突合。[画面・資産台帳](inventory.md) に依存関係と既存テストを記録した。
- [x] AC-03 — 配置、ライブラリ採否、共通部品、画面別の切替条件、削除・復旧単位を[移行設計](plan.md)に記録した。
- [x] AC-04 — テスト環境で4画面を撮影し、各3回の Lighthouse 測定から[比較基準](baseline.md)を作成した。
- [x] AC-05 — 親 Issue に紐付く10件を GitHub で確認し、担当と依存順を下表に記録した。

## 後続作業

順序は「基盤 → 共通 UI・ログイン → 画面群ごとの UI と動作 → 旧資産の削除 → 最終比較」。セキュリティ制約と回帰シナリオは共通 UI の試作時点で共有する。画面群の途中で使う新プラグイン・部品は、その画面の切替に先行して実装できる。

| Issue | 担当範囲と先行条件 | 受け渡し時の検証 |
| --- | --- | --- |
| [#1351 調査・設計](https://github.com/kohei-okazaki/work-3g/issues/1351) | 現行台帳、比較基準、後続範囲。今回の成果物。 | 上記 AC-01〜05。 |
| [#1352 ビルド基盤](https://github.com/kohei-okazaki/work-3g/issues/1352) | npm / Vite / strict TS / ESLint、Maven・Docker・CI/CD の資産受け渡し、README・検証手順。 | lockfile からのクリーンビルド、型・lint、JAR 内の参照先、Node を含まない実行段階、旧画面の表示。 |
| [#1353 共通 UI](https://github.com/kohei-okazaki/work-3g/issues/1353) | #1352 後。Tailwind、daisyUI の最終判断、デザイン規則、共通 Fragment とログインへの先行適用。 | 新旧 layout の CSS 分離、ログインの成否と登録・回復導線、フォーカス表示。 |
| [#1354 全画面 UI](https://github.com/kohei-okazaki/work-3g/issues/1354) | #1353 の部品を移行設計の画面順に適用。動作代替は #1355・#1356 と画面単位で同期。新規分析は #1347 の担当。 | 入力・確認・戻る・完了、空・エラー・結果を確認。#361 の幅 320 / 375 / 390 / 430 / 576 / 768 / 1024 / 1280 / 1920 px を継承。 |
| [#1355 DOM と状態](https://github.com/kohei-okazaki/work-3g/issues/1355) | #1352 後。共通 JS・password・reference・inline を TS / 標準 DOM / Alpine.js に移す。htmx・Motion は今回の用途では見送り。 | 二重送信、履歴復帰、日付欄、ダウンロード、メール候補、メニュー、モーダルを検証。#1297 の CSRF、#1302 の CSP と照合。 |
| [#1356 グラフ・入力補助](https://github.com/kohei-okazaki/work-3g/issues/1356) | #1352 後。Chart.js 4系、Lucide、日付、進捗、Validation Engine の代替。 | 配列の値・順序・件数、日付の送信、入力の追加・削除、サーバー検証の文言、キーボード操作。 |
| [#1302 CSP・XSS・ヘッダー](https://github.com/kohei-okazaki/work-3g/issues/1302) | #1352・#1353 から CSP と互換のある資産・部品設計を共有。#1355〜#1357 の inline / CDN 除去と同期し、#1293 の HTTPS 方針と整合させる。 | Report-Only で違反を確認してから適用。お知らせ本文・計算表示、CSRF、回復画面の Referrer-Policy、キャッシュ、他の HTTP ヘッダー。 |
| [#1357 旧資産削除](https://github.com/kohei-okazaki/work-3g/issues/1357) | #1354〜#1356 の完了後。依存元と動的参照が消えた旧 JS・CSS・画像・CDN・旧 layout を整理。 | 全画面と JAR に旧参照が残らず、読込失敗、二重初期化、画像欠落がない。旧版への切り戻しも確認。 |
| [#1358 性能・アクセシビリティ](https://github.com/kohei-okazaki/work-3g/issues/1358) | #1357 後に同条件で最終比較し、差分の原因を画面ごとに確認。 | 4画面の CSS / JS 転送量、リクエスト、LCP・CLS、Lighthouse 2スコア。キーボード、読み上げ、コントラスト、縮小モーションを手動確認。 |
| [#1359 Playwright・最終回帰](https://github.com/kohei-okazaki/work-3g/issues/1359) | #1352 後に架空データと共通シナリオの準備を開始し、各切替で拡張する。全移行後に CI の最終ゲートを実行。 | Chromium / Firefox / WebKit の主要導線、PC・モバイル・タブレット。JUnit、Checkstyle、SpotBugs、JaCoCo、TS、ESLint、Vite、Maven、Docker。 |

## #1352 ビルドと配信の確認

- [x] Node.js 24.15.0 と npm 11.12.1 で `npm ci`、監査（脆弱性0件）、strict 型検査、ESLint、Node テスト2件、開発・本番ビルドを確認した。検証用コピーで型エラーと未使用変数の検出、CSS と TypeScript の個別変更に伴うハッシュと参照の更新も確認した。
- [x] [標準検証](../../../verification.md) で依存先を含む JUnit 673件が成功し、スキップ0件。Dashboard の行カバレッジは97.48%。Checkstyle と SpotBugs の新規指摘は0件。
- [x] Maven の実行 JAR と CD 用 linux/amd64 イメージでログイン・ユーザ登録・パスワード再設定の入口を Chromium で確認した。幅1366 px と390 px、JAR はコンテキストパス `/dashboard` で CSP Report-Only、Docker はルートパスで CSP 強制。ハッシュ付き JS・CSS は HTTP 200 で、CSP 違反、ページ例外、外部資材要求は0件。
- [x] 生成した manifest、Thymeleaf フラグメント、JS、CSS の4件は Maven と配布イメージの両 JAR で同一だった。配布用 JRE には Node.js と npm が含まれないことを確認した。
- [x] Compose の開発ステージで同じ3画面を確認した。`spring-boot:run` のクラスパスで Vite の出力を先頭に置き、ホスト側の変更を監視して、再読み込みで DOM と CSS の変更が反映されることを確認した。
- [x] CI と CD の buildspec の構文、`java.sh` の監査対象と失敗時の停止、CD の Docker ビルドをローカルで検証した。AWS 上の CodeBuild 実行と ECR・ECS への配布確認は運用環境で行う。

## #1353 共通 UI とログインの確認

- [x] Tailwind CSS 4.3.5 を Vite の `ui` 入口に導入。ログイン画面でヘルプ・表・入力・通知・送信・ナビゲーションを確認し、[部品の利用例、デザイン規則、daisyUI を採用しない理由](../../../../ha-dashboard/UI.md)を記録した。
- [x] 開発・本番ビルドと配布用 linux/amd64 イメージのビルドに成功。本番用 UI の CSS は約15.3 KB、gzip で約4.1 KB。Maven の実行 JAR と生成資材を照合し、MockMvc でコンテキストパス配下の新旧入口と配信内容を確認した。
- [x] npm 監査、型検査、ESLint、Node テスト2件、標準検証676件が成功。スキップ・新規静的解析指摘は0件。Dashboard の行カバレッジは97.48%。
- [x] Chromium で幅 320 / 375 / 390 / 430 / 576 / 768 / 1024 / 1280 / 1920 px のログインとヘルプを確認。横方向のはみ出し、外部資材要求、ページ例外、CSP 違反は0件。
- [x] [Playwright 回帰テスト](../../../../ha-dashboard/e2e/dashboard.spec.ts) は CSP Report-Only・強制で各54件成功。Chromium・Firefox・WebKit の各3幅で入力・送信中表示、ログイン成否、登録・回復への遷移、モーダルのフォーカス復帰、ログアウトと旧画面の登録・照会・出力を検証した。

## #1355 DOM 操作と画面内の状態

- [x] [共通処理](../../../../ha-dashboard/frontend/components/)を TypeScript に移し、両レイアウトで送信制御、パスワード表示、ダイアログを共有した。メール候補は既存の Mailcheck 1.1.2 の単独 API を使用する。
- [x] [Alpine.js の CSP 対応版](https://alpinejs.dev/advanced/csp) 3.17.6 を採用した。メニュー、説明、日付、お知らせの状態を画面に閉じ、現行の CSP を維持する。Bootstrap JS の読み込みを外し、jQuery は #1356 の ValidationEngine を使う一括登録と肺活量計算に限定した。
- [x] 照会結果から検索条件を付けずに CSV・Excel の GET リンクを開く。今回の対象に非同期の部分更新はなく、ページ先頭への移動はブラウザー標準のスクロールで足りるため、[移行設計](plan.md)どおり htmx・Motion は導入しない。
- [x] npm 監査、型検査、ESLint、Node テスト2件、本番ビルドが成功。[標準検証](../../../verification.md)は依存先を含む676件が成功し、スキップと新規静的解析指摘は0件。Dashboard の行カバレッジは97.48%。
- [x] [ブラウザー回帰](../../../../ha-dashboard/e2e/dashboard.spec.ts)は Chromium・Firefox・WebKit の各3幅で Report-Only 72件が成功。マウスを置いたまま閉じるとメニューの表示と読み上げ状態がずれる問題を修正し、検証項目に追加した。CSP 強制でも72件が成功し、連続送信の抑止、履歴復帰と10秒後の解除、入力補助、ページ先頭への移動、日付、モーダル、お知らせ、CSRF、CSV・Excel 出力を確認した。

## #1356 グラフ・アイコン・入力補助

- [x] [Chart.js 4.6.3 の描画処理](../../../../ha-dashboard/frontend/components/health-chart.ts)とテンプレートを共通化し、TOP・照会にデータがある場合だけ読み込む。0件のTOPには未登録の説明と登録リンクを表示する。
- [x] Lucide 1.94.0 の使用アイコンを両入口に同梱した。ダウンロードは形式名も表示し、リンクとボタンに操作名を付けた。
- [x] 10件でグラフを同じ canvas に再描画し、3ブラウザーで狭幅と広幅を切り替えて日時目盛りを確認した。幅変更後の照会メニューが重なる問題を再現し、メディアクエリーの変更イベントで表示状態を同期した。
- [x] [入力補助](../../../../ha-dashboard/frontend/components/inputs.ts)を両入口で共用する。日付は既存の標準入力を維持し、進捗を入力・削除・リセット・履歴復帰時に更新する。一括登録と肺活量計算のブラウザー検証とサーバー検証でエラー欄を共用する。

## #1357 旧資産の削除

[テンプレート](../../../../ha-dashboard/src/main/resources/templates/) 38ファイル、[共通入口](../../../../ha-dashboard/frontend/entries/ui.ts)と動的 import、CSS の画像参照、Java、テスト、他モジュールの参照を照合した。36個のフラグメントと Lucide の29アイコンには利用先がある。Font Awesome の CDN と旧レイアウトの参照は移行済みで、削除対象のフォントはなかった。

| `src/main/resources/static` から削除した資材（圧縮版・マップを含む） | 件数 | 理由 |
| --- | ---: | --- |
| Bootstrap 本体、grid、reboot、bundle | 20 | レイアウトは Tailwind CSS、開閉操作は共通 UI に移行した。画像の CSP から埋め込み用の `data:` も外した。 |
| jQuery、jQuery UI、datepicker-ja、ui-icons | 14 | DOM 操作は TypeScript と Alpine.js、日付は標準入力に移行した。 |
| Validation Engine 本体・日本語版・CSS | 6 | HTML の入力制約と共通のエラー表示を利用する。 |
| Mprogress | 4 | 進捗は標準の progress 要素と TypeScript で更新する。 |
| 旧 Chart.js と CSS | 4 | TOP と照会で npm の Chart.js 4.6.3 を遅延読込する。 |
| layout、mobile、navigation、sort の CSS | 7 | 共通の ui.css に移行した。配信テストは manifest から現行 CSS を取得する。 |
| Mailcheck の JS | 2 | [メール候補](../../../../ha-dashboard/frontend/components/mail.ts)で同一ソースの 1.1.2 を npm 経由で取り込む。 |
| icon_csv、icon_xlsx、icon_home_green、icon_notice_green、icon_people の PNG | 5 | ダウンロードとナビゲーションは共通 UI のアイコンやラベルで表示する。 |

計62ファイルを削除した。手動配置する画像は `favicon.png` と `morning.svg` のみ。Docker の Node ステージではテンプレートを読み取り、画像は Maven ステージで JAR に収録する。切り戻す場合は旧版の JAR またはイメージをテンプレートと資材が揃った状態で使用する。

## 引き継ぐ未確認事項

- #1351 でブラウザー計測したのは代表4画面の指定状態。残りのビュー・部品は静的照合であり、全経路の操作や全幅での表示は #1354・#1359 で確認する。回復、CSV 一括、メール、計算 API、出力の結合試験は今回の測定に含めていない。
- #1302 のお知らせ表示には[許可書式](../../03_design/01_dashboard/設計書_1.6.お知らせ一覧機能.md#本文の許可書式)を適用する。[台帳の仕様差](inventory.md)については既存の動作をテストで特定し、業務仕様の変更が必要なら別途判断する。
- 実機の見え方、支援技術での操作、本番の通信条件とキャッシュ、ECR / ECS の稼働・復旧は未検証。AWS のビルド・配布経路はリポジトリの定義を確認した。

## #1302 のセキュリティ回帰

以下は事前対応時点の記録。以降の画面移行と #1357 で旧ライブラリと画像の `data:` 許可を廃止した。

| 移行前の確認 | 事前対応時点の対策 | 次の画面移行時に確認する操作 |
| --- | --- | --- |
| 通常と回復でヘッダー設定が異なり、共通レイアウトが外部 CSS を参照 | 両チェーンで共通ポリシーを適用。Bootstrap の組み込み画像用に画像だけ `data:` を許可する。HTTPS として受けた時だけ HSTS を返す | ログイン・回復・本人画面・403・ダウンロードで CSP と no-store を確認。TLS 終端を通す環境の確認は #1293 と合わせて行う |
| Excel ビューが通常のキャッシュ方針を上書き | Dashboard は添付ファイルの応答を送る前に no-store を設定 | 登録と照会の CSV・Excel それぞれで no-store、ファイル名、本人の出力内容を確認 |
| 保存されたお知らせ本文と計算結果を HTML として描画 | 本文には表示時に許可リストを適用し、計算値と単位は分けて表示 | 許可書式・絶対 HTTPS リンクの表示、他の属性の除去、見出し・入力エラーのテキスト表示 |
| TOP・照会でスクリプトに測定値を展開。フォーム初期化・戻る操作がインラインコードに依存 | グラフはエスケープ済みの属性から固定の系列を組み立て、外部 CSS を使用。画面のイベントは同一オリジンの JS で登録 | 空・複数件のグラフ、狭幅への変更、入力補助、メール候補、モーダル、戻る、POST ログアウト |
| 旧ライブラリを全画面に配信 | jQuery 3.7.1 と Chart.js 2.9.4 の npm 配布物を同梱。Chart.js はグラフの2画面でロード。Font Awesome CDN と jQuery UI・datepicker の読み込み、Bootstrap JS の重複を解消 | Bootstrap のモーダル・開閉、入力検証と進捗表示を再確認。新 UI の各ライブラリは [段階移行設計](plan.md) の切替条件で確認 |

jQuery の旧版の HTML 処理と Chart.js のオプション処理は、同じメジャー版内で修正済みの配布物を使用する。利用者の入力値は jQuery の HTML 挿入や Chart.js のオプションへ渡さない。[jQuery の修正内容](https://blog.jquery.com/2020/04/10/jquery-3-5-0-released/)・[Chart.js の修正対象版](https://github.com/advisories/GHSA-h68q-55jf-x68w)

事前検証は隔離環境で `DASHBOARD_CSP_REPORT_ONLY=true` を設定して起動し、開発者ツールで違反したディレクティブを確認する。同じ操作を設定の既定値（強制）でも確認する。テストには専用の架空データを使い、通信本文、Cookie、回復URL、画面トレースは保存しない。サーバー側の回帰は `ha-tools/scripts/verification/java.sh ha-dashboard` で実行する。


#1302 のローカル検証では、専用 MySQL と架空ユーザーを使い、Chromium で Report-Only を先に、次に同じポリシーの強制を確認した。対象はログイン・登録・回復・TOP・照会・単件入力・一括入力・問い合わせ・設定・両計算・お知らせの12画面。PC と狭幅のグラフ、モーダル、お知らせの展開、POST ログアウトを操作し、両モードで CSP 違反・ページ例外・外部資材要求は0件だった。TLS 終端後の実配信確認と、#1290 の新しいビルド生成物での回帰は各移行の受入時に行う。

最終の標準検証は依存モジュールを含む672件が成功（失敗・スキップ0件）。Dashboard の133件には、登録・照会の CSV と Excel の no-store、通常フォーム・非同期ヘッダー・multipart・ログアウト・回復の CSRF、37テンプレートの出力規約を含む。Dashboard の行カバレッジは97.48%、品質ゲートの新規静的解析指摘は0件。

### #1302 フロントエンド刷新後のレビュー

対象は `1a3aae909` 時点の ha-dashboard と今回の差分。上記の移行前レビューと照合し、通常・回復の両チェーンから画面表示、ダウンロード、エラー応答、Playwright の出力までを確認した。

| 対象 | 確認結果と対応 |
| --- | --- |
| [共通ヘッダー](../../../../ha-dashboard/src/main/java/jp/co/ha/dashboard/config/DashboardConfig.java) | 強制を既定とし、Report-Only でも同じ制限を使用する。画像の `data:` 許可は廃止済み。詳細設計に残っていた旧記述を修正した。 |
| [お知らせ本文](../../../../ha-dashboard/src/main/java/jp/co/ha/dashboard/news/NewsArticleView.java) | 一覧は従来から `from` を使用しており、未処理の本文を表示する経路は確認されなかった。直接生成時にも必ず許可書式を適用するようにした。見出しと問い合わせの入力は文字列として表示し、本文の許可属性とともに実ブラウザーで検査する。 |
| [画面資材](../../../../ha-dashboard/frontend/) | Tailwind CSS、Alpine.js の CSP 版、Lucide、Chart.js、Mailcheck を Vite で同一オリジンから配信する。グラフは表の属性から固定の系列を組み立てる。画面コードでのコンソール出力と動的なコード評価を ESLint で禁止した。 |
| [ブラウザー回帰](../../../../ha-dashboard/e2e/dashboard.spec.ts) | 遷移前の違反が DOM とともに消える問題を修正し、シナリオ単位で違反・ページ例外・外部通信の件数を検査する。WebKit は遷移中の 302・303 で取得できるヘッダーが限られるため、追従しない HTTP 要求と Spring のテストでも確認する。失敗時を含め、レポートに通信内容や例外本文を記録しない。 |

#### 再検証結果

- 依存モジュールを含む標準検証は679件成功、失敗・スキップなし。Dashboard の140件で通常・非同期ヘッダー・multipart・復旧・POST ログアウトの CSRF、本人限定の照会と出力、エラーの HTML・JSON、生成資材を含む39テンプレートを検査した。行カバレッジは97.49%。静的解析の新規指摘と npm 監査の指摘は0件。
- [ブラウザー回帰](../../../../ha-dashboard/README.md#csp-の事前検証)は Chromium・Firefox・WebKit の各3画面幅で11シナリオを実行し、Report-Only 99件、強制99件が成功。CSP 違反、ページ例外、外部通信の試行は両モードで0件。別の模擬ページではインラインスタイルの違反を全ブラウザーで検出し、強制時だけ適用を拒否することを確認した。
- ローカル HTTP では HSTS が返らず、Spring の HTTPS 模擬要求では HSTS が返る。実環境の TLS 終端を経由した応答は #1293 の確認対象とする。
