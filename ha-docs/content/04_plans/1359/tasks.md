# Dashboard 回帰テストの進捗

[受け入れ条件](spec.md)・[実行構成](plan.md)・[実行手順](../../../../ha-dashboard/README.md#ブラウザー回帰テスト)

## Phase 2　移行前の検証

- [x] AC-01　Playwright Test 1.65.2 を導入し、DashboardPlaywrightIT で専用 MySQL 9.7.4 と組み込みサーバーを起動。成功時と失敗時に JUnit の一時ディレクトリが残らないことを確認。
- [x] AC-02～04　[ブラウザー操作](../../../../ha-dashboard/e2e/dashboard.spec.ts)を Chromium、Firefox、WebKit の各エンジンで 1440×900、820×1180、390×844 の順に検証。各組み合わせで4件、合計36件が成功。実機は対象外。
- [x] AC-05　[Java CI](../../../../ha-infra/ci/buildspec-java-ci.yml) に組み込み、[JUnit XML](../../../../ha-dashboard/e2e/reporter.ts) の出力と失敗伝播をローカルで確認。修正前の17件の失敗で Maven と npm の終了コードは1。成功・失敗時の XML に架空メールアドレス、入力した測定値やセッション情報がないことを確認。buildspec の対象外ジョブ、ブラウザー導入失敗、E2E 失敗、XML 欠落、成功の分岐は npm を代替したシェルで確認。
- [ ] AC-05　実際の CodeBuild 環境でブラウザーの OS 依存導入・起動と JUnit レポート収集を確認する。AWS 上のジョブは実行していない。
- [x] AC-06　`bash ha-tools/scripts/verification/java.sh ha-dashboard` により Maven の clean verify、JUnit 673件（Dashboard 134件、失敗・スキップ0件）、Checkstyle・SpotBugs の新規指摘0件、JaCoCo の Dashboard 行カバレッジ97.48%を確認。npm 監査、型検査、ESLint、Node テスト2件、Vite ビルドも成功。
- [x] AC-06　`docker build --platform linux/amd64 -f Dockerfile.ha-dashboard -t ha-dashboard:verify .` が成功。外部ネットワークを遮断した専用 MySQL と配布イメージを接続し、JAR の manifest に記載された JS・CSS がログイン画面から参照され、3リクエストとも HTTP 200 になることを確認。

検証環境は Windows、JDK 25、Maven 3.9.11、Node.js 24.15.0、npm 11.12.1。WSL に JDK と Node.js がないため Git Bash を使用した。IDE と Maven のクラス出力の競合を避けるため、標準検証は同じソースを作業ツリー内の別ディレクトリにコピーして実行した。

### 移行前に検出した不具合と設計との照合

- スマホ幅では、ヘッダーの背景ぼかしによって固定メニューの位置がずれ、子項目が画面外になっていた。3エンジンで再現し、767.98px 以下に限ってヘッダーのぼかしを解除した。メニューがビューポート内にあり、タップで展開して入力・照会・モーダルを操作できることを検証した。
- モーダルはフォーカスが移ってから Escape で閉じる。確認からの戻り先は[設計1.1](../../03_design/01_dashboard/設計書_1.1.健康情報登録機能.md)のとおりブラウザー履歴に依存する。エラー時の入力値保持と、通常の入力画面から確認へ進んだ後の戻る・再編集を分けた。
- [設計1.0](../../03_design/01_dashboard/設計書_1.0.ログイン機能.md) のユーザ作成導線は現行のリンクに合わせた。移行前は健康情報が0件のときにカード内の専用案内が表示されず、当日の未登録通知とその登録リンクを確認した。[画面刷新](../1354/tasks.md)で専用案内も表示するようになった。

## Phase 5　移行後の最終回帰（2026-12-20）

**Playwright は CSP Report-Only 108件、強制108件の計216件が成功。失敗・スキップは0件。** Chromium・Firefox・WebKit の各エンジンで PC（1440×900）、タブレット（820×1180）、スマートフォン（390×844）をエミュレートし、各組み合わせで12シナリオを実行した。Chromium の PC では [320～1920 px の追加18幅](../1354/tasks.md)も検査した。

標準検証後の同じ資材で、[手順](../../../../ha-dashboard/README.md#csp-の事前検証)どおり `DASHBOARD_CSP_REPORT_ONLY` を `true`、`false` の順に指定し、`npm --prefix ha-dashboard run test:e2e:prebuilt` を実行した。両モードとも CSP 違反、ページ例外、外部通信の試行は0件。各実行後に `ha-dashboard/target/playwright.xml` の9組の件数と失敗数を照合し、架空メールアドレス、入力した測定値、セッション ID、回復 URL が含まれないことを確認した。

[#1302 の最終検証](../1351/tasks.md)後の `14717b89e` に対して、[ブラウザー操作](../../../../ha-dashboard/e2e/dashboard.spec.ts)を次の2点で拡張した。アプリケーション、認証方式、外部サービスの代替範囲、依存バージョンに変更はない。

- **別ユーザーの行を含む CSV**　同じケース内で作った2アカウントを使い、2行目だけ別人のIDにする。確認に進めず、共通エラーから TOP へ戻り、本人の先頭行も未登録であることを TOP と再照会で確認する。[サーバー側のテスト](../../../../ha-dashboard/src/test/java/jp/co/ha/dashboard/healthinfo/HealthInfoWebTest.java)で保存・登録・通知の呼び出しがないことも検証する。
- **ID 検索と CSV 出力**　本人の2件を一括登録し、詳細リンクから一方の健康情報 ID を取得する。登録日を含まない期間と ID を指定して検索し、一覧の詳細リンク、グラフの値、ダウンロードした CSV が同じ1件を示すことを確認する。

### 品質検証

Windows の Git Bash、JDK 25.0.2、Maven 3.9.11、Node.js 24.15.0、npm 11.12.1、Playwright Test 1.65.2 を使用した。WSL に Java と Node.js がないため Windows 上でツールを統一した。

| 対象 | 結果 |
| --- | --- |
| 標準検証 | `bash ha-tools/scripts/verification/java.sh --verbose ha-dashboard` が成功。Maven clean verify で JUnit 679件（common 209、db 60、business 270、dashboard 140）が成功。失敗・スキップなし。Checkstyle 違反と SpotBugs 新規指摘は0件。Dashboard の既知指摘は1件。JaCoCo は行97.49%、分岐85.28%。 |
| 画面資材 | npm audit の high 以上の検査、TypeScript、ESLint、Node テスト4件、Vite ビルドが成功。[公開画面のテスト](../../../../ha-dashboard/src/test/java/jp/co/ha/dashboard/config/DashboardCsrfWebTest.java)でログイン・ユーザ作成・回復の3画面と JS・CSS の HTTP 200 と配信内容を確認。 |
| 配布イメージ | `docker build --platform linux/amd64 -f Dockerfile.ha-dashboard -t ha-dashboard:verify .` が成功。Maven と配布イメージの両 JAR で manifest、共通 JS・CSS、遅延読込の JS 2件の SHA-256 が一致。旧資材と Playwright の同梱なし。今回はイメージの起動確認は行わず、HTTP 応答は MockMvc と組み込みサーバーで検証した。 |
| 失敗時の動作 | 一時テストで意図的に失敗させ、Playwright の終了コード1、XML の失敗1件と位置情報を確認。例外本文に入れた識別文字列はログ・XML・ブラウザーの出力に残らなかった。 |
| [Java CI](../../../../ha-infra/ci/buildspec-java-ci.yml) | buildspec の Dashboard 分岐を抜き出し、npm を代替して実行。対象外では実行せず、ブラウザー導入失敗・E2E 失敗・XML 欠落では異常終了し、XML 生成成功で正常終了した。 |
| 文書 | `npm --prefix ha-docs test` で13件成功。変更した文書のローカルリンクを照合した。 |

### 親 [#1290](https://github.com/kohei-okazaki/work-3g/issues/1290) の完了条件との照合

| 条件 | 確認範囲と残作業 |
| --- | --- |
| 技術構成・不要資材の削除 | Spring Boot と Thymeleaf を維持。[移行記録](../1351/tasks.md)と現行の [npm 依存](../../../../ha-dashboard/package.json)・JAR を照合。Tailwind CSS、TypeScript、Vite で共通 UI を配信し、Bootstrap・jQuery への依存を解消。 |
| デザイン・操作・業務導線 | [全画面の移行結果](../1354/tasks.md)と[主要画面の比較](../1354/comparison.md)を参照。今回の回帰には TOP の0件時の専用案内と登録リンクも含む。外部計算、通知、ストレージ、回復サービスなどはテスト用に置き換え、実サービスとの結合は未検証。 |
| 性能・アクセシビリティ | [#1358 の実測](../1358/results.md)とキーボード・タッチ操作の回帰で確認。実機、仮想キーボード、支援技術での確認は残る。 |
| セキュリティ・業務要件との差 | 認証・CSRF・本人限定の詳細と一括登録を検査。[要件 AC-15](../../01_requirements/01_dashboard/要件定義書.md)が求める行番号は内部例外にのみ含まれ、利用者には定型文と `DW0026` が表示される。行番号の案内は未対応。 |
| 品質・CI/CD・文書 | ローカルの品質検証と Docker ビルドを実施し、[実行・調査手順](../../../../ha-dashboard/README.md#ブラウザー回帰テスト)を更新。AWS 上の実行は行っていない。CodeBuild のブラウザー導入・起動・JUnit 収集、CD と TLS 終端後の応答は環境側での確認が必要。 |
