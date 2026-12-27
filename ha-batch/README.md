# ha-batch

dev の単発起動には最新の `batch_run_command` を使います。[内部疎通](../ha-infra/terraform/REFERENCE.md#cloud-map-の内部疎通)で 3 個の SG、両 API の監視と Track の署名付き登録を確認します。ALB 切替前に実行中のジョブを終了し、配布済みの Batch タグを維持します。

## 概要
健康管理アプリのバッチプロジェクト

## 実装とテストの入口

[各ジョブ](src/main/java/jp/co/ha/batch/) の Step 設定、Reader、Processor、Writer をたどる。[健康情報の Writer](src/main/java/jp/co/ha/batch/healthInfoFileRegist/HealthInfoFileRegistWriter.java) は明細ごとに登録専用の一時キーを発行し、共有の HTTP クライアントで送信する。チャンクとジョブ管理は Batch が担当する。

配置と依存の検査は [BatchArchitectureTest](src/test/java/jp/co/ha/batch/BatchArchitectureTest.java) で行う。[Java の検証手順](../ha-docs/verification.md) を参照する。

健康情報ファイル登録の対象は一般利用者。Writer は [HealthApiKeyService](../ha-business/src/main/java/jp/co/ha/business/healthinfo/service/HealthApiKeyService.java) で未削除の利用者に紐づくキーを発行する。

## 栄養情報JobSet と分析出力

[原本取得・手動配置・障害別の復旧手順](../ha-docs/food-import.md) ・ [AWS 接続なしで原本から API と分析出力まで確認する手順](../ha-docs/content/04_plans/1379/tasks.md#再実行)

通常は [JobSet](docker/nutrition_jobset.sh) を使う。WSL のリポジトリルートで [Compose の準備と S3 原本の配置](../ha-tools/docker/README.md#栄養情報の原本を-s3-に配置する) を行い、[DB 移行](../ha-db/README.md#マイグレーション)が V1.0.15 まで完了したことを確認する。local は Docker MySQL に登録する。取込結果は履歴とログで照合する。分析用 CSV 4種は local・dev とも原本と同じ S3 バケットの `analysis/YYYYMMDD/` 直下に保存する。日付は原本の配置日を使う。

```bash
docker compose --project-directory "$PWD" -f ha-tools/docker/docker-compose.yml build ha-batch
OBJECT_KEY=foods/import/20261222/20260327-mxt_kagsei-mext-000029402_02.xlsx
bash ha-batch/docker/nutrition_jobset.sh local 20261222 example-01 "$OBJECT_KEY"
```

JobSet は `export=true` を指定する。`PUBLISHED` のときだけ同じプロセスで [出力ジョブ](src/main/java/jp/co/ha/batch/nutrition/NutritionExportConfig.java)を実行する。重複は出力せず0、失敗は非0。新しい要求 ID を毎回使う。取込単独でも公開まで進む。公開後に同じ原本を再配置しても出力は始まらないため、分析用ファイルが必要なときは成功した取込 ID を指定して出力だけを実行する。

公開後に失敗した場合は、DB の成功履歴と実行終了を確認して **成功した取込 ID** だけを指定する。例は取込 ID 41。配置日ごとに `food.csv.gz` などの 圧縮 CSV 4種だけを同じキーで上書きし、退避ファイルは作らない。内容が同じ場合は照合のみで終了する。**過去の取込 ID を再送した場合も、その日の分析ファイルが指定した版に置き換わる。** DB の公開版は変わらない。

```bash
bash ha-batch/docker/nutrition_export.sh --importId 41
aws s3 cp s3://healthinfo-app-local/analysis/20261222/food.csv.gz - | gzip -t
```

[列と分析側の読取例](../ha-docs/content/03_design/03_batch/設計書_3.13.栄養情報ファイル連携バッチ.md)・[dev の受付と再送](../ha-infra/terraform/README.md#食品取込の再実行)を参照。dev は EventBridge Scheduler が毎日 01:00（日本時間）に ECS を起動する。予定時刻の前日分に原本がなければ `NO_INPUT` で正常終了する。日次・月次の JobSet は変更しない。

## 栄養情報取込バッチ

[起動シェル](docker/nutrition_import.sh)で `nutritionImportBatchJob` を実行する。local の引数は JobSet・単独取込ともに `local targetDate requestId objectKey [retryOf]`。バケットは [common-local.yml](../ha-common/src/main/resources/common-local.yml) の `aws.s3.backet` を使う。[配置先を確認](../ha-tools/docker/README.md#栄養情報の原本を-s3-に配置する)し、配置日直下の承認済みファイル名を指定する。両環境で取得時点の内容を読み、取得できなければ停止する。S3 のバージョニング設定は問わない。

```bash
docker compose --project-directory "$PWD" -f ha-tools/docker/docker-compose.yml build ha-batch
OBJECT_KEY=foods/import/20261222/20260327-mxt_kagsei-mext-000029402_02.xlsx
bash ha-batch/docker/nutrition_import.sh local 20261222 example-02 "$OBJECT_KEY"
```

dev の手動実行は専用タスクと同じ接続・権限を用意し、`SPRING_PROFILES_ACTIVE=dev bash ha-batch/docker/nutrition_import.sh s3 20261222 example-02 "$OBJECT_KEY"` を使う。任意の第5引数は両モードとも `retryOf`。新規公開後に分析出力まで行う場合は `nutrition_import.sh --export s3 ...` を使う。

未公開で失敗した場合は原因解消後、同じキー、新しい要求 ID と元の取込 ID で再実行する。例は `bash ha-batch/docker/nutrition_jobset.sh local 20261222 example-03 "$OBJECT_KEY" 40`。上書き後は修正後の原本を検証する。公開済みなら出力だけを再実行する。

初回公開は `PUBLISHED`、既に公開した内容は `DUPLICATE` で終了値0。失敗時は非0、ローカルのロック競合は50。異常時は [3.12 の照会 SQL と再開手順](../ha-docs/content/03_design/03_batch/設計書_3.12.栄養情報取込バッチ.md#結果と再開)で成功済みかを確認する。[dev の S3 取得と引数](../ha-docs/content/03_design/03_batch/設計書_3.12.栄養情報取込バッチ.md#dev-の起動例)は、[食品用タスクと起動設定](../ha-infra/terraform/README.md#食品成分表の自動取込)を使う。通常の Batch タスクには原本の読取と分析4表の書込を許可しない。[失敗の分類と再実行](../ha-docs/content/03_design/03_batch/設計書_3.11.栄養情報JobSet.md#停止・通知・復旧)を参照。

[合成ブックでの結合テスト](src/test/java/jp/co/ha/batch/nutrition/NutritionImportMySqlTest.java)は Docker 上の専用 MySQL で動く。開発 DB と AWS は使用しない。

```bash
mvn -f ha-pom/pom.xml -pl :ha-batch -am test -P local -Dgroups=integration -Dha.mysql.integration=true
```

起動判定と分析側の読取は Python 3.11 以上で確認できる。起動シェルの試験は WSL で実行し、Compose は代替コマンドに置き換える。

```bash
python3 -B ha-batch/src/test/shell/test_nutrition_jobset.py
python3 -B -m unittest discover -s ha-infra/terraform/02_analytics
```

## 食品成分表の検算

[FoodTableParser](src/main/java/jp/co/ha/batch/nutrition/FoodTableParser.java) は[文部科学省の本表第2章](../ha-docs/content/03_design/00_共通仕様/食品成分表の取込仕様.md)の取得済みストリームと版 ID を受け取る。原本をそのまま渡し、解析後の入力の解放はパーサーが行う。[取込ジョブ](../ha-docs/content/03_design/03_batch/設計書_3.12.栄養情報取込バッチ.md)は同じ原本のバイト列をチェックサム照合と解析に使う。

標準の Java 検証では[合成 Excel](src/test/java/jp/co/ha/batch/nutrition/FoodTableParserTest.java)だけを使う。実ファイルの[件数・代表値の検算](src/test/java/jp/co/ha/batch/nutrition/FoodTableOriginalIT.java)は、2026年3月27日訂正分をリポジトリ外に手動で保存し、ルートから次のコマンドで実行する。入力には保存し直していないファイルの絶対パスを指定する。AWS と DB は不要。

```bash
mvn -f ha-pom/pom.xml -pl :ha-batch -am -Dtest=FoodTableOriginalIT -Dsurefire.failIfNoSpecifiedTests=false "-Dfood.table.path=$HOME/Downloads/20260327-mxt_kagsei-mext-000029402_02.xlsx" -DargLine=-Xmx128m test
```

公開と終了値までの[原本検証](src/test/java/jp/co/ha/batch/nutrition/NutritionImportOriginalIT.java)では、現在のコードで JAR を作成し、専用 MySQL とループバック上の模擬 S3 に接続する。下記のファイルパスは試験サーバーの応答用で、バッチ本体はキーを指定して HTTP で取得する。原本の初回取込と同一プロセスでの圧縮 CSV 4種の出力、再投入、重複 ID の出力拒否、オブジェクト不在の順に別プロセスで起動する。元の版と DB 件数、4ファイルのキー・列・行数、推定値と単位を照合する。

```bash
mvn -f ha-pom/pom.xml -pl :ha-batch -am package -DskipTests
mvn -f ha-pom/pom.xml -pl :ha-batch -am test -Dtest=NutritionImportOriginalIT -Dsurefire.failIfNoSpecifiedTests=false "-Dfood.table.path=$HOME/Downloads/20260327-mxt_kagsei-mext-000029402_02.xlsx"
```

この試験では模擬 S3 に出力した4表を [分析側の読取処理](../ha-infra/terraform/02_analytics/nutrition.py)にも渡す。Python 3.11 以上を使い、`python3` 以外の実行名なら Maven の引数に `-Dfood.analysis.python=python` などを追加する。

## バッチ一覧
- [栄養情報JobSet と分析出力](#栄養情報jobset-と分析出力)は、新規公開時のみ4表を連携する。
- [栄養情報取込バッチ](#栄養情報取込バッチ)（docker/nutrition_import.sh）は、食品成分表を検証して版単位で公開する。
- ヘルスチェックAPIバッチ：docker/health_check.sh
    - 概要：APIサーバ起動しているかをチェックするAPIを呼び出すバッチ
- 健康情報ファイル登録バッチ：docker/health_info_file_regist.sh
    - 概要：指定フォーマットのJSONの情報をもとに健康情報管理API_健康情報登録APIを呼び出すバッチ
- 月次健康情報集計バッチ：docker/monthly_health_info_summary.sh
    - 概要：特定の月の健康情報を検索し、CSVに変換し、S3へのアップロードを行うバッチ
- 健康情報連携バッチ：docker/health_info_migrate.sh
    - 概要：指定した日の健康情報をha-trackへ連携する。
- AWS SQS取込バッチ：docker/aws_sqs_import.sh
    - 概要：SQSからAPI通信ログのメッセージを取得し、API_LOGに登録する。
- データパージバッチ：docker/data_purge.sh
    - 概要：論理削除済みで保持期間の条件に合致するデータを物理削除する。
- 日次データ分析連携JobSet：docker/daily_analysis_jobset.sh
    - 概要：指定した年月日の健康情報/ユーザ情報/API通信ログ/バッチ実行ログをCSVファイルに出力し圧縮してS3へ転送するための各子シェルでジョブを実行する。
- 日次健康情報データ分析連携バッチ：docker/daily_analysis_health_info.sh
    - 概要：指定した年月日の健康情報をCSVファイルに出力し圧縮してS3へ転送する。
- 日次ユーザ情報データ分析連携バッチ：docker/daily_analysis_user.sh
    - 概要：指定した年月日のユーザ情報をCSVファイルに出力し圧縮してS3へ転送する。
- 日次API通信ログデータ分析連携バッチ：docker/daily_analysis_api_log.sh
    - 概要：指定した年月日のAPI通信ログをCSVファイルに出力し圧縮してS3へ転送する。
- 日次バッチ実行ログデータ分析連携バッチ：docker/daily_analysis_batch_log.sh
    - 概要：指定した年月日のバッチ実行ログをCSVファイルに出力し圧縮してS3へ転送する。

## 設計書

[バッチ設計書一覧](../ha-docs/content/03_design/03_batch/)を参照。

## Spring Batchの実行履歴

`spring-boot-starter-batch-jdbc`により、既存のDataSourceとTransactionManagerを使って
全ジョブの実行履歴を`BATCH_*`テーブルへ保存する。
シェルの`common.sh`で生成した`run.id`は文字列のジョブパラメータとして
`BATCH_JOB_EXECUTION_PARAMS`の`PARAMETER_NAME = 'run.id'`に保存される。
栄養情報取込では同じ実行 ID を `FOOD_IMPORT_HISTORY.JOB_EXECUTION_ID` に保存し、Slack を呼ばず起動元に結果を返す。栄養情報ファイル連携も通知は起動元に任せ、実行 ID と取込 ID で出力試行を追跡する。その他のジョブではSlack通知の`id`は、そのパラメータに紐づく`JOB_EXECUTION_ID`となる。

既存環境では、新しいバッチを実行する前に
`V1.0.3__spring_batch_6_job_instance_sequence.sql`をFlywayで適用する。
ローカルのDocker Compose環境ではFlywayが有効なため、WSLでリポジトリのルートから
`bash ha-tools/docker/docker.sh build`を実行すると、イメージの再ビルドとサービス起動に続いて
起動時にマイグレーションが適用される。起動ログで成功を確認してから通常のバッチ起動シェルを実行する。
`docker.sh build`自体はha-batchのジョブを実行しない。
Docker Compose以外の環境では通常のFlyway手順で適用する。
このマイグレーションは`BATCH_JOB_SEQ`をBatch 6用の`BATCH_JOB_INSTANCE_SEQ`へ変更し、
既存の採番値と実行履歴を引き継ぐ。既存の初期化SQLの再実行や採番値のリセットは行わない。
`spring.batch.jdbc.initialize-schema=never`は維持し、スキーマはFlywayで管理する。

保存結果は次のSQLで確認できる。

```sql
SELECT e.JOB_EXECUTION_ID, i.JOB_NAME, e.STATUS, p.PARAMETER_VALUE AS RUN_ID
FROM BATCH_JOB_EXECUTION e
JOIN BATCH_JOB_INSTANCE i ON i.JOB_INSTANCE_ID = e.JOB_INSTANCE_ID
JOIN BATCH_JOB_EXECUTION_PARAMS p ON p.JOB_EXECUTION_ID = e.JOB_EXECUTION_ID
WHERE p.PARAMETER_NAME = 'run.id'
ORDER BY e.JOB_EXECUTION_ID DESC;
```

通常の起動スクリプトは毎回異なる`run.id`を渡すため、同じ対象日でも新しいジョブとして実行する。
同じジョブ名・識別パラメータで完了済みの実行を再度起動した場合は、Spring Batchの重複実行判定が働く。

## ログ
- 文字コード：UTF-8
- 配置先：
    - local環境：/var/app/log
    - dev環境：/var/app/log
    - ファイル名：batch-${log_level}.log
