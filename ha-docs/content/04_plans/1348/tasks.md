# #1348 進捗

- [x] 既存の登録、照会、目標、CSV、分析、蓄積経路を調査
- [x] AC-01・02　ha-db の移行、Mapperと専用MySQLのテスト
- [x] AC-02・03　ha-business の共通計算・入力検証と境界テスト
- [x] AC-04　ha-api、ha-root-api、ha-root-front の契約、権限と更新テスト
- [x] AC-04〜06　ha-dashboard の入力・照会・グラフ・目標・CSVと回帰テスト
- [x] AC-06　ha-batch と ha_track の入力・蓄積と互換性テスト
- [x] AC-01〜06　要件、設計、OpenAPI、DB資料の更新と品質検証

## 受入条件と確認先

| 条件 | 確認内容 | 主なテスト |
| --- | --- | --- |
| AC-01 | V1.0.9移行後も旧行を参照でき、未登録はNULL | DashboardUserInfoMigrationTest、MapperMySqlTest |
| AC-02 | 数値の範囲、精度、負数、体重との大小、欠測 | BodyCompositionTest、HealthInfoOpenApiIntegrationTest、Trackのapi/tests.py |
| AC-03 | 境界での四捨五入、筋肉量との独立性、除脂肪体重 | BodyCompositionTest、dashboard.spec.ts |
| AC-04 | 単票・一括、一覧・詳細、権限、更新省略と解除、マスク | HealthInfoWebTest、HealthInfoEditApiControllerTest、listEdits.test.mjs、BusinessComponentsTest |
| AC-05 | 最新と前回差、増減両方向の達成、基準維持、欠測を含む推移 | DashboardUserTransactionTest、dashboard.spec.ts、health-chart.test.ts |
| AC-06 | CSVの旧形式と拡張形式、分析連携、DynamoDB属性 | HealthInfoReaderTest、CsvModelContractTest、BatchProcessorTest、dynamodb_integration.py |

## ローカル検証

- Java 25・Spring Boot 4.2.0 の通常テストは重複を除いて1,116件成功（common 216、db 87、business 302、root-api 147、api 57、dashboard 240、batch 67）。全7モジュールでアーキテクチャ検査、JaCoCo基準、Checkstyle・SpotBugsの既知指摘との比較を通過。既知99件、新規0件。記載したテストはスキップ0件。
- 標準スクリプトの clean がWindowsで失敗したため、Maven verify（local,ci-quality）で再検証。Dashboardの系列の期待値とマスク切替のテスト分離、BatchのH2定義を修正後、両モジュールを依存先込みで再実行した。Dashboardは同じソースでビルド済みのアセットを使用。Batchは別の作業コピーで検証し、変更ソースの一致を確認。

- Dashboard は TypeScript・ESLint・フロントテスト8件とビルドに成功。Chromium、Firefox、WebKit のPC・タブレット・スマートフォンで回帰テスト135件が成功。その後、グラフモデルを変更した際にTOPの追加漏れを検出して修正し、新規の目標変更を含む影響範囲36件を再実行して全件成功。
- 日次10列・月次12列のヘッダー順とGlue月次表の全12列を照合。実測3列が末尾に同順で追加され、Glueではすべて double であることを確認。

- 一般APIとMySQLの結合テストは33件成功（DB 19、業務 11、一般API 3）。既存行の移行、測定値の保持・解除、所有者不一致の拒否、目標変更時の基準とOpenAPI契約を確認。
- 管理画面は ESLint・型検査と Vitest 174件が成功。行カバレッジ84.48%。管理編集ではキーの省略と明示的なnullを区別する。
- Trackは Ruff、書式、システムチェックと単体テスト32件が成功。カバレッジ91%。隔離したDynamoDB Localでの結合テスト4件も成功。
- 3つのOpenAPIファイルを読み込み、体組成の要求・応答5スキーマの項目と精度を照合。設計書サイトはテスト14件と静的生成に成功。
- Terraform 02_analytics は fmt、初期化、validate、TFLint に成功。実AWSでの plan・apply、実データの書換え、外部へのファイル送信は実施していない。旧新ファイル混在時のAthena照会と日次・月次の配布権限を運用前に確認する。

## 仕様確認

GitHubでIssue本文とコメント、Spring Docsでフォーム検証、AWS DocumentationでDynamoDB PutItem、TerraformでAWS Provider 6.75.0のGlueテーブルを確認。Springのガイドは版指定がなく、採用版の動作をテストで確認した。Docker MCPの接続を確認し、ルートからComposeを自動検出できなかったため配置ファイルとテスト用コンテナを直接確認した。

Context7の資料検索は月間利用枠の上限で失敗したため、[MyBatis](https://mybatis.org/mybatis-3/sqlmap-xml.html)、[Vue](https://vuejs.org/guide/essentials/forms.html)、[DRF](https://www.django-rest-framework.org/api-guide/fields/) の公式資料と、採用版（MyBatis Spring Boot Starter 4.1.0、Vue 3.5.48、DRF 3.18.3）のテストで補った。

## 脆弱性検査

TrivyによるIaC検査の終了コードは0。レポートはリポジトリ直下の target/security/ 以下の各対象名の JSON と XML。Dashboard は npm audit 終了コード0、検出0件。

| 対象 | Critical | High | Medium | Low | 不明 |
| --- | ---: | ---: | ---: | ---: | ---: |
| 01_applications | 0 | 0 | 6 | 14 | 0 |
| 02_analytics | 0 | 0 | 0 | 1 | 0 |
| cloudformation | 0 | 0 | 1 | 3 | 0 |

変更したGlue定義には検出なし。02_analytics の Low は既存の cloudwatch_logs.tf（AWS-0017）。他の対象の Medium は既存の DynamoDB（AWS-0024）、ネットワーク（AWS-0178）、RDS（AWS-0077・0176・0177）、S3（AWS-0090）、CloudFormation（AWS-0001）。基盤設定の変更は別途影響調査が必要なため今回は変更せず、配布前に運用側で対応要否を再確認する。今回の修正に伴う脆弱性の修正・再検査、例外申請・承認・期限設定はない。
