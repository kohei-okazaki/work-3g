# ha-batch

dev の単発起動には最新の `batch_run_command` を使います。[内部疎通](../ha-infra/terraform/REFERENCE.md#cloud-map-の内部疎通)で 3 個の SG、両 API の監視と Track の署名付き登録を確認します。ALB 切替前に実行中のジョブを終了し、配布済みの Batch タグを維持します。

## dev の定期実行と手動復旧

[時刻・有効化と費用](../ha-infra/terraform/README.md#dev-バッチの定期実行) ・ [単発実行](../ha-infra/terraform/REFERENCE.md#ha-batch起動) ・ [障害調査](../ha-infra/terraform/REFERENCE.md#定期実行の確認と障害対応)

| 起動単位 | Spring Batch のジョブ名 | 既定の時刻（JST） | 式 | 業務引数 |
| --- | --- | --- | --- | --- |
| `health_check` | `healthCheckBatchJob` | 5分ごと | `cron(0/5 * * * ? *)` | なし |
| `monthly_health_info_summary` | `monthlyHealthInfoSummaryBatchJob` | 毎月1日 03:00 | `cron(0 3 1 * ? *)` | 前月 `m` |
| `health_info_migrate` | `healthInfoMigrateBatchJob` | 毎日 00:30 | `cron(30 0 * * ? *)` | 前日 `d` |
| `aws_sqs_import` | `awsSqsImportBatchJob` | 15分ごと | `cron(0/15 * * * ? *)` | なし |
| `data_purge` | `dataPurgeBatchJob` | 毎日 04:00 | `cron(0 4 * * ? *)` | 従来の保持期間を使用 |
| `daily_analysis_jobset` | `dailyAnalysisJobSet` | 毎日 02:00 | `cron(0 2 * * ? *)` | 子に同じ前日 `d` |
| `nutrition_import` | `nutritionImportBatchJob` | 毎日 01:00 | `cron(0 1 * * ? *)` | なし（固定キー） |

- [dev の起動処理](src/main/java/jp/co/ha/batch/base/EcsJobRunner.java)は `scheduledTime` のオフセット付き日時を日本時間に直す。再配送時も対象日・月を固定し、手動の `d=YYYYMMDD`・`m=YYYYMM` との併用は拒否する。手動では新しい文字列 `run.id` と各処理の必須引数を渡す。食品取込は `run.id` だけで起動し、定期実行では `run.id=scheduled` と `scheduledTime` で再配送を識別する。健康情報ファイル登録は手動専用。local の Compose と起動シェルに自動起動はない。
- 共有 MySQL で同一ジョブを排他し、日次の親と子は同じロックを使う。競合時は待機せず非0で終了し、同じ予定時刻で正常終了済みなら再処理しない。日次の途中失敗時は送信済みのファイル・通知を確認し、失敗した子と未実行分だけを順番に再送する。 AI健康分析は区分と基準日ごとに業務 DB の所有権で排他し、通信中にロック用の接続を保持しない。
- Spring Batch の失敗を終了値へ反映する。定期の開始・終了と死活確認の結果はログで確認し、失敗はインフラから通知する。死活異常のメールと成果物の送信は継続する。

## 概要
健康管理アプリのバッチプロジェクト

## 実装とテストの入口

[Amazon Bedrock のローカル設定](../ha-tools/bedrock/README.md)は Dashboard と共通です。local はスタブで起動し、[起動試験](src/test/java/jp/co/ha/batch/ApplicationStartupTest.java)もスタブを使います。定期分析は[週月共通の Job](src/main/java/jp/co/ha/batch/aihealth/AiHealthAnalysisConfig.java)で実行します。

[各ジョブ](src/main/java/jp/co/ha/batch/) の Step 設定、Reader、Processor、Writer をたどる。[健康情報の Writer](src/main/java/jp/co/ha/batch/healthInfoFileRegist/HealthInfoFileRegistWriter.java) は明細ごとに登録専用の一時キーを発行し、共有の HTTP クライアントで送信する。チャンクとジョブ管理は Batch が担当する。

配置と依存の検査は [BatchArchitectureTest](src/test/java/jp/co/ha/batch/BatchArchitectureTest.java) で行う。[Java の検証手順](../ha-docs/verification.md) を参照する。

健康情報ファイル登録の対象は一般利用者。Writer は [HealthApiKeyService](../ha-business/src/main/java/jp/co/ha/business/healthinfo/service/HealthApiKeyService.java) で未削除の利用者に紐づくキーを発行する。

## 週間・月間AI健康分析

[起動引数・終了状態・復旧手順](../ha-docs/content/03_design/03_batch/設計書_3.14.週間・月間AI健康分析バッチ.md)を参照。日次 JobSet・月次集計とは独立して `aiHealthAnalysisBatchJob` を起動する。[dev の定期起動](../ha-infra/terraform/README.md#dev-の-ai-健康分析)は週次・月次とも初期停止。

1. WSL でリポジトリのルートに移動し、[Compose の準備](../ha-tools/docker/README.md)と `ha-batch/docker/const.txt` の `BASE_DIR` を確認する。MySQL に既存の Flyway V1.0.18 までが適用されていることを確認する。
2. local の Bedrock 設定は既定のスタブを使う。検証用の一般利用者が Dashboard で AI 利用に同意し、定期分析を有効にして、対象期間内に健康情報を登録する。該当者がいなくても正常終了する。
3. 変更後のイメージをビルドし、大文字の区分と分析終了日（日本時間の前日以前）を渡す。

```bash
docker compose --project-directory . -f ha-tools/docker/docker-compose.yml build ha-batch
bash ha-batch/docker/ai_health_analysis.sh WEEKLY 20261227
bash ha-batch/docker/ai_health_analysis.sh MONTHLY 20261130
```

`analysisType` に応じて `d` を含む7日間または30日間を集計する。定期起動では `d` の代わりにオフセット付きの `scheduledTime` を渡し、日本時間の予定日の前日までを扱う。シェルの `run.id` は毎回新しくなる。

終了値は正常・上限到達が0、引数不正が1、シェルの競合が50、Job 失敗が非0。終了ログ `AI_HEALTH_ANALYSIS` で理由・件数を確認する。上限到達や障害の後は、先行実行の停止と未確定の試行を確認し、同じ区分・末日で再実行する。成功済みの同一条件は再利用し、未確定の通信は再送しない。

[引数の試験](src/test/java/jp/co/ha/batch/base/AiHealthJobParametersValidatorTest.java)・[終了判定の試験](src/test/java/jp/co/ha/batch/aihealth/AiHealthAnalysisStepTest.java)・[専用 MySQL とスタブの試験](src/test/java/jp/co/ha/batch/aihealth/AiHealthAnalysisJobMySqlTest.java)・[シェル試験](src/test/shell/test_ai_health_analysis.py)で確認する。

## 栄養情報の取込と分析出力

ルートから WSL で起動する。取込は引数なしで起動し、日次分析には処理対象日（YYYYMMDD）を1個指定する。取込と日次分析は独立している。

```bash
bash ha-batch/docker/nutrition_import.sh
bash ha-batch/docker/daily_analysis_jobset.sh 20261222
```

- [nutrition_import.sh](docker/nutrition_import.sh) は `nutritionImportBatchJob` だけを起動する。取込後に分析出力は実行しない。
- [日次分析](../ha-docs/content/03_design/03_batch/設計書_3.5.日次データ分析連携JobSet.md) は健康情報、ユーザ、API 通信ログ、バッチ実行ログ、食品の順。異常終了で後続を止める。各ジョブのシェルがロックを取得できない場合は終了コード50。
- [食品の出力](../ha-docs/content/03_design/03_batch/設計書_3.13.日次栄養情報データ分析連携バッチ.md)だけを再送するには `bash ha-batch/docker/daily_analysis_nutrition.sh 20261222`。[`dailyNutritionJob`](src/main/java/jp/co/ha/batch/analysis/DailyNutritionConfig.java) が同一時点の4表を抽出し、原本未配置日にも `analysis/20261222/` 直下の食品4表を gzip CSV で出力・照合する。過去日を指定しても使うのは現在の食品マスタ。未登録・転送失敗は異常終了する。
- dev の既定時刻は取込 01:00、日次 02:00（JST）。[日次の親](src/main/java/jp/co/ha/batch/analysis/DailyAnalysisJobSetConfig.java) は食品構成時に5本、未構成時に4本の子を同一タスク内で順次実行する。

## 栄養情報取込バッチ

[Compose と S3](../ha-tools/docker/README.md#栄養情報の原本を-s3-に配置する) を準備し、DB に V1.0.19 まで適用する。[起動例](#栄養情報の取込と分析出力)のとおり、初回も再実行も `nutrition_import.sh` を引数なしで実行する。`flock` で多重起動を防ぎ、毎回新しい `run.id` を生成する。異常終了時は起動元に終了コードを返す。

`aws.s3.backet` の `foods/import/20260327-mxt_kagsei-mext-000029402_02.xlsx` を参照する。未配置は `NO_INPUT` で異常終了し、取込履歴・マスタを変更しない。dev は ECS の非ゼロ終了を監視し、既存の経路で Slack に通知する。一覧・取得の失敗は異常終了。承認済み原本の SHA-256、形式と整合性を検証する。同じ内容でも毎回、実行中の一意制約で排他し、4表を単一取引で全件削除・登録・照合する。失敗時は既存の4表を維持し、履歴を別取引で記録する。

[要件と取込仕様](../ha-docs/content/03_design/03_batch/設計書_3.12.栄養情報取込バッチ.md) ・ [結果の照合と復旧](../ha-docs/food-import.md)

[合成ブックでの結合テスト](src/test/java/jp/co/ha/batch/nutrition/NutritionImportMySqlTest.java)と[単独ジョブの試験](src/test/java/jp/co/ha/batch/BatchJobMySqlTest.java)は Docker 上の専用 MySQL で動く。開発 DB と AWS は使用しない。

```bash
docker build --pull -f Dockerfile.mysql -t mysql:9.7.4.1-work3g.1 .
mvn -f ha-pom/pom.xml -pl :ha-batch -am test -P local -Dgroups=integration -Dha.mysql.integration=true
```

起動判定と分析側の読取は Python 3.11 以上で確認できる。起動シェルの試験は WSL で実行し、Compose は代替コマンドに置き換える。

```bash
python3 -B ha-batch/src/test/shell/test_nutrition_batch.py
python3 -B -m unittest discover -s ha-infra/terraform/02_analytics
```

## 食品成分表の検算

[FoodTableParser](src/main/java/jp/co/ha/batch/nutrition/FoodTableParser.java) は[文部科学省の本表第2章](../ha-docs/content/03_design/00_共通仕様/食品成分表の取込仕様.md)の取得済みストリーム を受け取る。原本をそのまま渡し、解析後の入力の解放はパーサーが行う。[取込ジョブ](../ha-docs/content/03_design/03_batch/設計書_3.12.栄養情報取込バッチ.md)は同じ原本のバイト列をチェックサム照合と解析に使う。

標準の Java 検証では[合成 Excel](src/test/java/jp/co/ha/batch/nutrition/FoodTableParserTest.java)だけを使う。実ファイルの[件数・代表値の検算](src/test/java/jp/co/ha/batch/nutrition/FoodTableOriginalIT.java)は、2026年3月27日訂正分をリポジトリ外に手動で保存し、ルートから次のコマンドで実行する。入力には保存し直していないファイルの絶対パスを指定する。AWS と DB は不要。

```bash
mvn -f ha-pom/pom.xml -pl :ha-batch -am -Dtest=FoodTableOriginalIT -Dsurefire.failIfNoSpecifiedTests=false "-Dfood.table.path=$HOME/Downloads/20260327-mxt_kagsei-mext-000029402_02.xlsx" -DargLine=-Xmx128m test
```

公開と終了値までの[原本検証](src/test/java/jp/co/ha/batch/nutrition/NutritionImportOriginalIT.java)では、現在のコードで JAR を作成し、専用 MySQL とループバック上の模擬 S3 に接続する。下記のファイルパスは試験サーバーの応答用で、バッチ本体はキーを指定して HTTP で取得する。初回と同じ原本の再取込、未配置、取込からの自動出力がないこと、別プロセスでの圧縮 CSV 4種の出力を検査する。

```bash
mvn -f ha-pom/pom.xml -pl :ha-batch -am package -DskipTests
mvn -f ha-pom/pom.xml -pl :ha-batch -am test -Dtest=NutritionImportOriginalIT -Dsurefire.failIfNoSpecifiedTests=false "-Dfood.table.path=$HOME/Downloads/20260327-mxt_kagsei-mext-000029402_02.xlsx"
```

この試験では模擬 S3 に出力した4表を [分析側の読取処理](../ha-infra/terraform/02_analytics/nutrition.py)にも渡す。Python 3.11 以上を使い、`python3` 以外の実行名なら Maven の引数に `-Dfood.analysis.python=python` などを追加する。

## バッチ一覧
- [週間・月間AI健康分析](#週間月間ai健康分析)（docker/ai_health_analysis.sh）は、同意済みで定期分析を有効にした一般利用者を対象に実行する。
- [栄養情報取込バッチ](#栄養情報取込バッチ)（docker/nutrition_import.sh）は、食品成分表を検証して4表を全件更新する。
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
- データパージバッチ：docker/data_purge.sh（[AI健康分析の復旧と保持期限](../ha-docs/content/03_design/00_共通仕様/AI健康分析の実行と履歴.md)を先に処理し、続いて設定順に利用者・APIログを整理する。追加引数なし）
    - 概要：論理削除済みで保持期間の条件に合致するデータを物理削除する。
- 日次データ分析連携JobSet：docker/daily_analysis_jobset.sh
    - 概要：健康情報、ユーザ情報、API通信ログ、バッチ実行ログ、食品マスタの順に各子シェルを起動し、指定日の圧縮CSVをS3へ転送する。
- 日次健康情報データ分析連携バッチ：docker/daily_analysis_health_info.sh
    - 概要：指定した年月日の健康情報をCSVファイルに出力し圧縮してS3へ転送する。
- 日次ユーザ情報データ分析連携バッチ：docker/daily_analysis_user.sh
    - 概要：実行時点の未削除ユーザ情報をCSVファイルに出力し、指定日のS3キーへ圧縮して転送する。
- 日次API通信ログデータ分析連携バッチ：docker/daily_analysis_api_log.sh
    - 概要：指定した年月日のAPI通信ログをCSVファイルに出力し圧縮してS3へ転送する。
- 日次バッチ実行ログデータ分析連携バッチ：docker/daily_analysis_batch_log.sh
    - 概要：指定した年月日のバッチ実行ログをCSVファイルに出力し圧縮してS3へ転送する。
- 日次栄養情報データ分析連携バッチ：docker/daily_analysis_nutrition.sh
    - 概要：日次分析の5本目または[単独再送](#栄養情報の取込と分析出力)で、現在の食品マスタ4表を指定日の圧縮CSVとしてS3へ転送し、照合する。

## 設計書

[バッチ設計書一覧](../ha-docs/content/03_design/03_batch/)を参照。

## Spring Batchの実行履歴

`spring-boot-starter-batch-jdbc`により、既存のDataSourceとTransactionManagerを使って
全ジョブの実行履歴を`BATCH_*`テーブルへ保存する。
シェルの`common.sh`で生成した`run.id`は文字列のジョブパラメータとして
`BATCH_JOB_EXECUTION_PARAMS`の`PARAMETER_NAME = 'run.id'`に保存される。
栄養情報取込では Java が実行ごとに UUID を生成し、ログの `requestId` と配置確認後に作る取込履歴の `REQUEST_ID` に使用する。Spring Batch の実行 ID を `FOOD_IMPORT_HISTORY.JOB_EXECUTION_ID` に保存する。日次栄養情報データ分析連携は取込と独立して実行し、[出力ジョブの実行 ID](../ha-docs/content/03_design/03_batch/設計書_3.13.日次栄養情報データ分析連携バッチ.md#保存と実行履歴)で結果を追跡する。この2ジョブと AI健康分析の通知は起動元に任せる。その他のジョブの手動実行ではSlack通知の`id`は、そのパラメータに紐づく`JOB_EXECUTION_ID`となる。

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
