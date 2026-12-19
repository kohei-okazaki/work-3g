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

## 引き継ぐ未確認事項

- #1351 でブラウザー計測したのは代表4画面の指定状態。残りのビュー・部品は静的照合であり、全経路の操作や全幅での表示は #1354・#1359 で確認する。回復、CSV 一括、メール、計算 API、出力の結合試験は今回の測定に含めていない。
- #1352 で npm 依存の正確な版・Node との互換性を固定する。#1353 の試作で daisyUI の採否を確定し、#1355・#1302 で Alpine.js と実際の CSP を照合する。旧資産の削除は #1357 で最終的な利用元を確認して判断する。
- #1302 でお知らせの許容 HTML と運用を確認する。[台帳の仕様差](inventory.md)については既存の動作をテストで特定し、業務仕様の変更が必要なら別途判断する。
- 実機の見え方、支援技術での操作、本番の通信条件とキャッシュ、ECR / ECS の稼働・復旧は未検証。AWS のビルド・配布経路はリポジトリの定義を確認した。
