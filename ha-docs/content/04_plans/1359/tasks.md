# Dashboard 回帰テストの進捗

[受け入れ条件](spec.md)・[実行構成](plan.md)・[実行手順](../../../../ha-dashboard/README.md#ブラウザー回帰テスト)

- [x] AC-01　Playwright Test 1.65.2 を導入し、DashboardPlaywrightIT で専用 MySQL 9.7.4 と組み込みサーバーを起動。成功時と失敗時に JUnit の一時ディレクトリが残らないことを確認。
- [x] AC-02～04　[ブラウザー操作](../../../../ha-dashboard/e2e/dashboard.spec.ts)を Chromium、Firefox、WebKit の各エンジンで 1440×900、820×1180、390×844 の順に検証。各組み合わせで4件、合計36件が成功。実機は対象外。
- [x] AC-05　[Java CI](../../../../ha-infra/ci/buildspec-java-ci.yml) に組み込み、[JUnit XML](../../../../ha-dashboard/e2e/reporter.ts) の出力と失敗伝播をローカルで確認。修正前の17件の失敗で Maven と npm の終了コードは1。成功・失敗時の XML に架空メールアドレス、入力した測定値やセッション情報がないことを確認。buildspec の対象外ジョブ、ブラウザー導入失敗、E2E 失敗、XML 欠落、成功の分岐は npm を代替したシェルで確認。
- [ ] AC-05　実際の CodeBuild 環境でブラウザーの OS 依存導入・起動と JUnit レポート収集を確認する。AWS 上のジョブは実行していない。
- [x] AC-06　`bash ha-tools/scripts/verification/java.sh ha-dashboard` により Maven の clean verify、JUnit 673件（Dashboard 134件、失敗・スキップ0件）、Checkstyle・SpotBugs の新規指摘0件、JaCoCo の Dashboard 行カバレッジ97.48%を確認。npm 監査、型検査、ESLint、Node テスト2件、Vite ビルドも成功。
- [x] AC-06　`docker build --platform linux/amd64 -f Dockerfile.ha-dashboard -t ha-dashboard:verify .` が成功。外部ネットワークを遮断した専用 MySQL と配布イメージを接続し、JAR の manifest に記載された JS・CSS がログイン画面から参照され、3リクエストとも HTTP 200 になることを確認。

検証環境は Windows、JDK 25、Maven 3.9.11、Node.js 24.15.0、npm 11.12.1。WSL に JDK と Node.js がないため Git Bash を使用した。IDE と Maven のクラス出力の競合を避けるため、標準検証は同じソースを作業ツリー内の別ディレクトリにコピーして実行した。

## 検出した不具合と設計との照合

- スマホ幅では、ヘッダーの背景ぼかしによって固定メニューの位置がずれ、子項目が画面外になっていた。3エンジンで再現し、767.98px 以下に限ってヘッダーのぼかしを解除した。メニューがビューポート内にあり、タップで展開して入力・照会・モーダルを操作できることを検証した。
- モーダルはフォーカスが移ってから Escape で閉じる。確認からの戻り先は[設計1.1](../../03_design/01_dashboard/設計書_1.1.健康情報登録機能.md)のとおりブラウザー履歴に依存する。エラー時の入力値保持と、通常の入力画面から確認へ進んだ後の戻る・再編集を分けた。
- [設計1.0](../../03_design/01_dashboard/設計書_1.0.ログイン機能.md) のユーザ作成導線は現行のリンクに合わせた。健康情報が0件のときにカード内の専用案内が表示されない既知の差は残る。テストでは当日の未登録通知とその登録リンクを確認する。

## 親 Issue #1290 との照合

Spring Boot、Thymeleaf、既存の認証・認可を維持し、Phase 2 の移行前の回帰テストを整備した。Phase 3～4 の UI・ライブラリ移行、全画面のデザイン・性能・アクセシビリティ、実機確認は各工程で扱う。Phase 5 で移行後の画面に合わせて再実行し、セキュリティ最終確認と併せて #1359 の完了を判定する。
