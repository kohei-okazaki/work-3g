# #1412 実施記録

[受入条件](spec.md) ・ [実装と移行の計画](plan.md)

## 変更と検証

- [x] AC-01 [共通部品の SDK モック](../../../../ha-common/src/test/java/jp/co/ha/common/aws/AwsS3ComponentTest.java) 14件。取得時の版指定なし、応答サイズ、EOF、未存在、権限不足、認証失敗、条件付き書込、クライアント再利用と解放を確認。
- [x] AC-02 [Flyway 移行](../../../../ha-db/src/test/java/jp/co/ha/db/mapper/FoodMigrationTest.java) 1件と [既存の取込処理](../../../../ha-business/src/test/java/jp/co/ha/business/component/FoodImportMySqlTest.java) 5件。MySQL 9.7.4 で旧履歴行の保持、旧列の削除、バケットとキーだけでの登録、部分指定・空白の拒否、再適用、競合とロールバックを確認。
- [x] AC-02・03 [バッチの試験](../../../../ha-batch/src/test/java/jp/co/ha/batch/nutrition/)と起動試験 22件。未承認ファイルを同じキーの承認済みファイルで置き換えて再試行し、SHA-256 の変化と公開を確認。別名での重複、公開後の連携、ETag と圧縮後の内容の照合も検証。
- [x] AC-02・03 取得済みの承認原本による追加試験 2件。模擬 S3、配布用 JAR と専用 MySQL で18分類・2,538食品・53成分・134,514明細を照合。分析用4表、重複、未存在時の終了値を確認。
- [x] AC-04 WSL で Compose 設定、シェル構文と [起動試験](../../../../ha-batch/src/test/shell/test_nutrition_batch.py) 7件。分析側の Python 試験 9件。同日の上書き、4表の欠落・版の混在・gzip の破損、読取拒否を含む。
- [x] AC-05 Terraform 1.17.3、AWS Provider 6.75.0。`01_applications` の fmt・validate・TFLint、モック69件と JSONata 2.0.6 によるイベント、引数、異常終了、結果と通知の試験に成功。dev ルートから検証し、子モジュールのリージョン別プロバイダーにはモックを使用。
- [x] AC-05 旧構成の状態を共有する Terraform モック3件。旧構成同士と新構成への移行を比較すると、今回増えた差分は専用 IAM・ライフサイクル・Step Functions の更新と、版管理の `forget` のみ。共用バケットと鍵は変更なし。RDS とセキュリティグループ2件の差分は旧構成同士でも再現した。実際の plan に関係のない変更があれば反映を止める。
- [x] AC-01〜04 同日上書きへの変更後、専用 MySQL で DB 24件・業務18件・バッチ2件の結合テストが成功。上記の個別試験との重複を含む。
- [x] 設計書の自動試験45件、静的生成と出力試験5件に成功。DB ツール21件、Ruff の検査と書式確認に成功。Excel と DDL の取込履歴の列順・物理名・論理名を比較した。初期データは変更前から7シートのため、4シート固定のテストを DML 一覧との照合に変更し、運動マスタ2表の複数行 INSERT は1行ずつの書式に揃えて比較した。
- [x] AC-01〜04 列削除後の `java.sh --all` は1,335件、同日の上書き試験を追加した後は7モジュールの1,336件が成功。失敗・スキップともに0件。Checkstyle・SpotBugs の新規指摘なし。JaCoCo の基準を満たし、規則・既知指摘・下限に変更なし。作業場所の既存ビルド成果物がロックされていたため、同じソースの検証用コピーを使用した。
- [x] AC-02・03 修正後の配布用 JAR を dev 設定でも追加確認。模擬 S3、試験用の認証情報と専用 MySQL を使った。版情報のないイベント引数で既定バケットから取得して `PUBLISHED`、`AWS_S3_BACKET` で別バケットを指定した手動取込で `DUPLICATE`。両方で実際の取得元・ファイル名・SHA-256、結果 JSON の `If-None-Match` を確認。
- [ ] AC-05 実 AWS の権限・イベント・通知・保存期間の確認。今回の対象外。[local の確認](../../../../ha-tools/docker/README.md#栄養情報の原本を-s3-に配置する)・[dev の手順](../../../../ha-infra/terraform/README.md#食品成分表の自動取込)に従い承認後に実施する。

## 分析ファイルの出力先変更

- [x] 追加依頼により分析連携の完了 JSON の作成・照会を廃止した。取込結果 JSON は維持する。分析側は固定の4表を読み、版・主キー・表間の参照と全組合せを照合する。出力時の件数と取込 ID はジョブの実行記録に残る。CSV だけでは元の取込 ID、出力時の行数、SHA-256 は照合できない。修正前は出力キーが5件になり、4表のみの読取で JSON の欠落エラーとなることを再現。修正後は出力7件、専用 MySQL 2件、分析用 Python 9件の試験に成功した。`java.sh ha-batch` で依存先を含む4モジュール803件が成功し、失敗・スキップ・静的解析の新規指摘は0件。JaCoCo の基準も満たした。

- [x] AC-03 [3.13](../../03_design/03_batch/設計書_3.13.日次栄養情報データ分析連携バッチ.md#出力) の local 出力先を原本と同じ S3 バケットに変更した。dev も配置日の直下に合わせた。ローカルの結果 JSON は維持し、分析ファイル用のマウントを廃止した。
- [x] 追加依頼を受け、同じ配置日は退避せず固定の4キーを上書きするよう変更した。同日に最初に公開した履歴行をロックし、別の取込 ID でも直列化する。DB の列・履歴・公開切替は変更しない。過去の成功取込 ID で再送した場合も、その日の分析ファイルが指定した版になる。
- [x] 修正前は完了済みの出力があると更新に失敗することを再現。修正後に Mapper 10件、業務3件、出力7件、専用 MySQL 2件が成功。中断後の再送、別版による上書き、既存の日次ファイルの維持、異なる取込の並行出力後に4表のバイト列がいずれか一方の取込と完全に一致することを確認した。
- [x] local の配布用 JAR と承認原本の2試験を再実行した。初回は模擬 S3 が [SDK の分割転送](https://docs.aws.amazon.com/AmazonS3/latest/userguide/checking-object-integrity-upload.html)の区切りを保存して照合に失敗した。模擬 S3 が本体だけを保存するよう修正し、既定の SDK 設定で同一バケットに出力された圧縮 CSV 4件のキー、件数と内容を照合した。
- [x] dev の配布用 JAR でも `AWS_S3_BACKET` をテスト用に変更し、取込元と同じ模擬バケットに旧内容の4表を用意した。4件とも `If-Match` で上書きされた。更新した4表を [分析用 Python](../../../../ha-infra/terraform/02_analytics/nutrition.py) で読み、18分類・2,538食品・53成分・134,514明細を照合した。
- [x] 出力 IAM・KMS は日付直下の4表の名前に限定し、通常タスクには旧階層と日付直下の食品キーの両方を明示拒否した。モックで2タスクのバケット一致、4表の条件付き上書き、一覧の範囲、分析用 CSV による再起動の防止を確認した。既存オブジェクトの移行と AWS への反映は行っていない。

## DB とセキュリティ

追加依頼により、当初の「列を残して NULL を登録する」方針を変更した。版管理専用のテーブルはない。未リリースの V1.0.15 で `FOOD_IMPORT_HISTORY` の旧版識別列を削除し、バケットとキーの組だけを検証する。Java、MyBatis の登録・照会、DB.xlsx、DDL、SQL 生成画面の列定義からも除いた。食品マスタの版、重複判定の索引と業務トランザクションは維持する。

旧列名は過去の Flyway ファイル、削除処理、移行前後のテストでのみ参照する。移行すると旧列の値は失われる。履歴行と他の列は保持する。既存環境では退避の要否を確認し、旧バッチを停止してから移行する。管理画面の配信基盤と Terraform State 用バケットは変更しない。

ローカルの開発 DB は V1.0.10 まで適用済み。対象テーブルと廃止対象の列は存在しなかったため、DB を変更せずコンテナを元の停止状態に戻した。専用 MySQL で修正前の移行 SQL に列の残存を検出し、修正後は `information_schema.COLUMNS` に該当列がないことを確認した。

HEAD `36cf95d04` との差分で S3 の取得範囲、KMS の暗号化コンテキスト、通常タスクの明示拒否、条件付き書込、履歴とログを確認した。新規の認証設定・依存追加はない。実環境やリモート State には接続していない。

Trivy 0.77.0 の `security.py iac` を変更前と変更後に実行。終了コードはいずれも 0。初回のサンドボックス内検査は一時ディレクトリの権限エラーで終了コード 2 となり、権限のある環境で再検査した。出力先変更後の初回は Trivy の PATH 未設定で終了コード 1。既存の実行ファイルを指定して再検査し、終了コード 0。変更前後で指摘 ID・ファイル・重要度別の増減はない。変更前のレポートは `target/tf1412/before/target/security/`。

| 検査対象 | Critical | High | Medium | Low | 不明 | 変更後のレポート |
| --- | ---: | ---: | ---: | ---: | ---: | --- |
| アプリ基盤 | 0 | 0 | 6 | 14 | 0 | `target/security/01_applications.{json,xml}` |
| 分析基盤 | 0 | 0 | 0 | 1 | 0 | `target/security/02_analytics.{json,xml}` |
| 計算 API | 0 | 0 | 1 | 3 | 0 | `target/security/cloudformation.{json,xml}` |

Medium は DynamoDB の復旧、VPC フローログ、RDS のバックアップ・認証・削除保護、共用 S3 の版管理、計算 API のログ。共用 S3 の自動有効化は本件の対象要件と矛盾するため行わない。原本は配置元で保管し、上書き後に同一原本の再取得を保証しない。既存の版管理を停止せず、非現行版の自動失効を外すため保管費とデータの保持期間は反映前に確認する。他の指摘は別機能の可用性・費用・認証に影響するため本変更に含めない。例外申請・承認・期限設定なし。

## 調査と検証に用いたもの

- Skill は `specification-driven`、`spring-boot-development`、`python-development`、`terraform-development`、`code-change-verification`、`security-review` を使用した。
- GitHub MCP で Issue の本文とコメント、AWS Documentation で現行オブジェクトの取得と ETag による条件付き上書き、Springdocs でプロファイル、Context7 で AWS SDK と MySQL の制約・排他制御、Docker MCP でローカル MySQL の状態と起動・停止を確認した。MCP での SQL 照会が失敗したため、既存コンテナで Flyway 適用履歴とスキーマの件数だけを照会した。版別の挙動は実際の依存関係・MySQL コンテナでも確認した。
- Terraform MCP は通常起動時の接続が失敗したため、同じサーバーを WSL から起動し、AWS Provider 6.75.0 の版管理リソースと IAM ポリシー定義を照合した。[管理対象からの除外](https://developer.hashicorp.com/terraform/language/block/removed)と [MySQL の CHECK 名](https://dev.mysql.com/doc/refman/9.7/en/create-table-check-constraints.html)は公式資料と試験結果を突き合わせた。

## 変更ファイル一覧

作業開始時の未コミット変更を含む 79 ファイル。新規ファイルは V1.0.15 と本計画の3文書。

| ディレクトリ | ファイル |
| --- | --- |
| `.` | `ARCHITECTURE.md` |
| `ha-batch` | `README.md` |
| `ha-batch/docker` | `nutrition_export.sh`、`nutrition_import.sh`、`nutrition_jobset.sh` |
| `ha-batch/src/main/java/jp/co/ha/batch/nutrition` | `NutritionExportConfig.java`、`NutritionExportFiles.java`、`NutritionExportTasklet.java`、`NutritionExportWriter.java`、`NutritionImportConfig.java`、`NutritionImportFiles.java`、`NutritionImportTasklet.java`、`NutritionImportValidator.java` |
| `ha-batch/src/main/resources` | `application.yml` |
| `ha-batch/src/test/java/jp/co/ha/batch` | `ApplicationStartupTest.java` |
| `ha-batch/src/test/java/jp/co/ha/batch/nutrition` | `FoodTableFixture.java`、`NutritionExportTaskletTest.java`、`NutritionImportFilesTest.java`、`NutritionImportMySqlTest.java`、`NutritionImportOriginalIT.java`、`NutritionImportTaskletTest.java` |
| `ha-batch/src/test/shell` | `test_nutrition_jobset.py` |
| `ha-business/src/main/java/jp/co/ha/business/food/dto` | `FoodExport.java` |
| `ha-business/src/main/java/jp/co/ha/business/food/service` | `FoodExportService.java` |
| `ha-business/src/test/java/jp/co/ha/business/component` | `FoodImportMySqlTest.java` |
| `ha-business/src/test/java/jp/co/ha/business/food/service` | `FoodExportServiceTest.java`、`FoodImportServiceTest.java` |
| `ha-common` | `README.md` |
| `ha-common/src/main/java/jp/co/ha/common/aws` | `AwsS3Component.java` |
| `ha-common/src/test/java/jp/co/ha/common/aws` | `AwsS3ComponentTest.java` |
| `ha-db` | `README.md` |
| `ha-db/src/main/java/jp/co/ha/db/dto` | `FoodImportResult.java` |
| `ha-db/src/main/java/jp/co/ha/db/entity` | `FoodImportHistory.java` |
| `ha-db/src/main/java/jp/co/ha/db/mapper` | `FoodImportHistoryMapper.java` |
| `ha-db/src/main/resources/db/migration` | `V1.0.15__food_import_source.sql` |
| `ha-db/src/main/resources/jp/co/ha/db/mapper` | `FoodImportHistoryMapper.xml` |
| `ha-db/src/test/java/jp/co/ha/db/mapper` | `FoodMapperTest.java`、`FoodMigrationTest.java` |
| `ha-docs` | `README.md` |
| `ha-docs/content/01_requirements/00_system` | `用語集.md` |
| `ha-docs/content/01_requirements/03_batch` | `要件定義書.md` |
| `ha-docs/content/01_requirements` | `要件トレーサビリティ.md` |
| `ha-docs/content/02_basic-design/03_batch` | `バッチ処理.md` |
| `ha-docs/content/02_basic-design/08_database` | `データ管理.md` |
| `ha-docs/content/02_basic-design/09_infrastructure` | `実行環境と運用.md` |
| `ha-docs/content/03_design/00_共通仕様` | `食品成分表の取込仕様.md` |
| `ha-docs/content/03_design/03_batch` | `設計書_3.11.栄養情報JobSet.md`、`設計書_3.12.栄養情報取込バッチ.md`、`設計書_3.13.栄養情報ファイル連携バッチ.md` |
| `ha-docs/content/03_design` | `機能一覧.md` |
| `ha-docs/content/04_plans/1372` | `spec.md` |
| `ha-docs/content/04_plans/1373` | `plan.md`、`spec.md`、`tasks.md` |
| `ha-docs/content/04_plans/1374` | `plan.md`、`spec.md`、`tasks.md` |
| `ha-docs/content/04_plans/1412` | `plan.md`、`spec.md`、`tasks.md` |
| `ha-docs/db` | `DB.xlsx` |
| `ha-docs/db/ddl` | `FOOD_IMPORT_HISTORY.sql` |
| `ha-docs/store` | `db.js` |
| `ha-docs/tests` | `db-mod.test.mjs` |
| `ha-infra/terraform/01_applications/environments/dev` | `variables.tf` |
| `ha-infra/terraform/01_applications/modules` | `nutrition.tf`、`nutrition_events.tf`、`nutrition_workflow.tf`、`s3.tf`、`variables.tf` |
| `ha-infra/terraform/01_applications/modules/tests` | `nutrition.mjs`、`security.tftest.hcl` |
| `ha-infra/terraform/02_analytics` | `nutrition.py`、`test_nutrition.py` |
| `ha-infra/terraform` | `README.md`、`REFERENCE.md` |
| `ha-tools/db/tests` | `test_dml_gen.py`、`test_excel.py` |
| `ha-tools/docker` | `README.md` |
