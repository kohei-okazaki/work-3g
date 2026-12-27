# 食品成分表の更新・復旧手順

[要件と担当範囲](content/01_requirements/要件トレーサビリティ.md#食品と栄養管理) ・ [業務と出典](content/02_basic-design/07_common/食品と栄養管理.md) ・ [JobSet](content/03_design/03_batch/設計書_3.11.栄養情報JobSet.md) ・ [定時起動の検証記録](content/04_plans/nutrition-schedule/tasks.md)

**障害対応では、先に[公開の有無](#取込結果と公開版を照合する)を判定する。** タスクが異常終了しても DB は確定済みの場合がある。公開済みなら[出力だけを再送](#出力だけを再送する)する。実行中・停止不明なら再投入しない。

## 原本を特定する

1. 文部科学省の[公式公開ページ・正誤表](https://www.mext.go.jp/a_menu/syokuhinseibun/mext_00001.html)で「日本食品標準成分表（八訂）増補2023年」の本表の直下にある[第2章（データ）Excel 1.9 MB](https://www.mext.go.jp/content/20260327-mxt_kagsei-mext-000029402_02.xlsx)を手動で保存する。アミノ酸・脂肪酸・炭水化物の各編、索引、正誤表は配置しない。リンク変更時は[文科省の一覧と利用条件](https://www.mext.go.jp/a_menu/syokuhinseibun/index.html)から公表履歴と配布ページをたどり直す。
2. 原本を再保存・編集・CSV 変換せず、取得日、配布 URL、版名、公表年月、更新日、訂正日、ファイル名、サイズと SHA-256 を管理記録に残す。2023年4月公表、2026年3月27日訂正分は `表全体!BJ1` の更新日も同日。原本ディレクトリで下記を実行し、1,973,402 バイト、`0d5a77077dd6cd91cbc2e6e317b8b218a38728c409eed452f1c10635a0d3099c` と照合する。ETag を原本の識別に使わない。
3. [正誤表](https://www.mext.go.jp/content/20260327-mxt_kagsei-mext-000029402_16.xlsx)の対象食品番号・項目・訂正後の値と[照合記録](content/03_design/00_共通仕様/食品成分表の取込仕様.md#正誤表との照合)を確認する。現行は67項目中66項目が一致。残る `11316` の備考は配布表の「油で調理」を維持する。正誤表を手で再適用しない。未知の差異やハッシュ変更は[新版の承認](#訂正版と出典を更新する)まで配置を止める。

```bash
file=20260327-mxt_kagsei-mext-000029402_02.xlsx
wc -c < "$file"
sha256sum "$file"
```

## 配置前の確認

| 対象 | 作業 |
| --- | --- |
| AWS を使わない local 試験 | [結合確認の実行手順](content/04_plans/1379/tasks.md#再実行)へ進む。ローカル原本、ループバックの模擬 S3、専用 Docker MySQL を使う。以下の AWS コマンドは実行しない。 |
| 通常の local JobSet | [Compose と設定バケットの準備](../ha-tools/docker/README.md#栄養情報の原本を-s3-に配置する)が必要。原本と分析出力は S3。配置後に[起動シェル](../ha-batch/README.md#栄養情報jobset-と分析出力)を手動実行する。 |
| 承認済み dev | [01_applications の準備](../ha-infra/terraform/README.md#食品成分表の自動取込)に従う。既定は未構成。基盤担当が dev ルートで `terraform output -json nutrition_import` を確認し、対象アカウント・東京リージョン、`enabled=true`、`bucket`、`key_pattern`、`kms_key_arn`、`schedule_arn`、`schedule_expression`、`timezone`、`cluster_arn`、`import_task_arn`、`export_task_arn`、`log_group`、`dlq_url` を照合する。出力なし・不一致・停止中は配置しない。 |

- DB は [V1.0.15](../ha-db/src/main/resources/db/migration/V1.0.15__food_import_source.sql) 以降。取込と出力の専用タスクの配布版、RDS 接続、監視と SNS → Amazon Q → 専用 Slack の通知経路を確認する。スケジュールが `cron(0 1 * * ? *)`、`Asia/Tokyo` で有効なことを確認する。既存処理の完了と配置前の公開版・世代・同日出力の有無を確認する。
- [配置ロール](../ha-infra/terraform/01_applications/modules/nutrition.tf)は対象入力キーの `s3:PutObject` と指定鍵の `kms:GenerateDataKey`。単一 PUT、指定 KMS 鍵の ARN、S3 経由・対象オブジェクトの暗号化コンテキストに限定。公開 ACL は付けない。[SSE-KMS の権限](https://docs.aws.amazon.com/AmazonS3/latest/userguide/UsingKMSEncryption.html)に従い、読取担当には対象の `s3:GetObject` と `kms:Decrypt` が必要。取込タスクは原本キーの一覧・読取と分析4キーの一覧・読取・条件付き書込、再送専用タスクは分析4キーの操作だけに限定する。
- 配置担当が閲覧権限を持たない場合、運用担当が実行履歴・ログ・通知・DB を照合する。再実行は対象クラスターとタスク定義への `ecs:RunTask`、対象の実行・タスクロールへの `iam:PassRole`、状況確認には `ecs:DescribeTasks` が必要。AWS 反映、上書き、障害注入、DB 復旧は承認された対象と時間内に限る。

## dev に手動配置する

原本ディレクトリで `BUCKET`、`KMS_KEY_ARN` に確認済みの値を設定する。格納先は `s3://<bucket-name>/foods/import/YYYYMMDD/` の直下。日付は日本時間の**配置日**で、原表の更新日や再実行日とは独立する。同一キーの偶発的な上書きを避けるため、新規配置の例では [If-None-Match](https://docs.aws.amazon.com/AmazonS3/latest/userguide/conditional-writes.html) を指定する。

```bash
day=$(TZ=Asia/Tokyo date +%Y%m%d)
key="foods/import/$day/$file"
aws s3api put-object --region ap-northeast-1 --bucket "$BUCKET" \
  --key "$key" --body "$file" --if-none-match '*' \
  --server-side-encryption aws:kms --ssekms-key-id "$KMS_KEY_ARN"
```

条件不成立なら既存処理を調査する。**処理完了まで同じキーを変更しない。** バッチは取得時点の現行オブジェクトを読む。配置した時点では起動しない。

[EventBridge Scheduler](../ha-infra/terraform/01_applications/modules/nutrition_events.tf) が毎日 **01:00（日本時間）** に前日分の ECS タスクを起動する。12月22日に配置した原本なら12月23日 01:00 の対象。日付は配送時刻にかかわらず予定時刻から決める。対象キー未配置は `NO_INPUT` で正常終了する。締切後に過去日のキーに置いた場合、翌日の定時処理では拾わないため、[手動起動](#取込を再実行する)で対応する。

## 取込結果と公開版を照合する

1. dev は予定時刻付近に開始した食品用 ECS タスクと CloudWatch Logs の `log_group`、local はシェルの実行ログを開く。取込の `requestId`、`jobExecutionId`、`importId`、`versionId` と件数を突き合わせる。ログ保持は dev で30日。定時の `NO_INPUT` は対象日を確認して終了する。取込 ID と取込履歴は作られない。
2. [3.12 の照会 SQL](content/03_design/03_batch/設計書_3.12.栄養情報取込バッチ.md#結果と再開)の要求 ID を今回の値に替え、`FOOD_IMPORT_HISTORY` と `BATCH_JOB_EXECUTION` の状態、配置日・キー、SHA-256、再試行元と件数を照合する。取込結果 JSON は出力しない。ジョブ実行 ID、取込 ID、版 ID は別の番号。
3. 成功履歴の取込 ID を `@import_id` に指定して、[版・公開管理](content/02_basic-design/08_database/データ管理.md#食品成分表と食事履歴)と物理件数を照合する。例の ID は全て置き換える。

```sql
SET @import_id = 41;
SELECT H.IMPORT_ID, H.IMPORT_STATUS, H.SHA256, V.VERSION_ID, V.VERSION_STATUS,
       V.UPDATED_ON, V.CORRECTION_NO, V.CITATION, V.SOURCE_URL,
       P.VERSION_ID AS CURRENT_VERSION, P.GENERATION, P.ACTIVE_IMPORT_ID,
       P.MAX_UPDATED_ON, P.MAX_CORRECTION_NO,
       (SELECT COUNT(*) FROM FOOD_CATEGORY_MT WHERE VERSION_ID = V.VERSION_ID) AS categories,
       (SELECT COUNT(*) FROM FOOD_MT WHERE VERSION_ID = V.VERSION_ID) AS foods,
       (SELECT COUNT(*) FROM NUTRIENT_MT WHERE VERSION_ID = V.VERSION_ID) AS nutrients,
       (SELECT COUNT(*) FROM FOOD_NUTRITION_MT WHERE VERSION_ID = V.VERSION_ID) AS amounts
FROM FOOD_IMPORT_HISTORY H JOIN FOOD_VERSION V ON V.IMPORT_ID = H.IMPORT_ID
JOIN FOOD_PUBLICATION P ON P.PUBLICATION_ID = 1
WHERE H.IMPORT_ID = @import_id;
```

- 正常完了時はジョブ `COMPLETED`、新規公開直後の履歴・版 `PUBLISHED`、公開版 ID 一致、世代が1増加、処理権 NULL。分析出力が失敗すると親ジョブは `FAILED` でも履歴は `PUBLISHED`。後続の公開があれば旧成功版は `ARCHIVED`。読込＝追加＋変更＋同一、エラー0。初回は読込・追加各2,538、変更・同一・廃止各0、除外13。訂正版は廃止を別計上する。ファイルや見出しの異常はエラー食品数0でも失敗し得る。
- 初回の物理件数は順に18、2,538、53、134,514。食品数×成分数＝明細数。[食品検索](content/03_design/01_dashboard/設計書_1.13.1.食品検索画面.md)と[一般 API](content/03_design/02_api/openapi.yaml)で `01039` が「ゆで」、100 g が95 kcal、出典・訂正日が一致することを確認する。

## 分析出力を照合する

新規公開時は同じプロセスで実行する `nutritionExportBatchJob` のジョブ実行 ID を次の SQL と `importId=` のログから追う。再送は新しい `run.id` になる。取込履歴だけでは出力完了を判定できない。

```sql
SELECT E.JOB_EXECUTION_ID, E.STATUS, E.START_TIME, E.END_TIME, R.PARAMETER_VALUE AS RUN_ID
FROM BATCH_JOB_EXECUTION E
JOIN BATCH_JOB_INSTANCE I ON I.JOB_INSTANCE_ID = E.JOB_INSTANCE_ID
JOIN BATCH_JOB_EXECUTION_PARAMS A ON A.JOB_EXECUTION_ID = E.JOB_EXECUTION_ID
JOIN BATCH_JOB_EXECUTION_PARAMS R ON R.JOB_EXECUTION_ID = E.JOB_EXECUTION_ID
WHERE I.JOB_NAME = 'nutritionExportBatchJob' AND A.PARAMETER_NAME = 'importId'
  AND A.PARAMETER_VALUE = CAST(@import_id AS CHAR) AND R.PARAMETER_NAME = 'run.id'
ORDER BY E.JOB_EXECUTION_ID DESC;
```

- `COMPLETED`、ログの `EXPORTED`（転送あり）または `VERIFIED`（全件一致）、ECS の終了コード0 を確認する。ログの版・出力先・件数を DB と突き合わせる。
- 同じバケットの `analysis/YYYYMMDD/` 直下に `food_category.csv.gz`、`food.csv.gz`、`nutrient.csv.gz`、`food_nutrition.csv.gz` があることを確認する。初回のデータ行数は上記の物理件数と同じ。CSV 内の改行を考慮し、[分析側の読取例](content/03_design/03_batch/設計書_3.13.栄養情報ファイル連携バッチ.md#分析側での参照)で配置日・版 ID・取込 ID を指定し、全行の版、主キーと参照、`01039` の `FIB-` が推定 1.3000 g であることを確認する。取込 ID は CSV に含まれない。
- 4表の更新中は混在し得る。欠落・版違い・件数不一致・読取拒否なら分析を保留する。キーが同日の他の成功取込で置き換わっていないか確認する。

## 障害時の判断

先に[実行履歴と通知の対照表](content/03_design/03_batch/設計書_3.11.栄養情報JobSet.md#停止通知復旧)を確認する。通知がなくても実行履歴、ECS の停止理由、CloudWatch アラームと DLQ を確認する。アラーム名で配送とタスク異常を切り分け、発生時刻から ECS タスクとログをたどる。実行入力・例外本文・認証情報・個人の記録を共有ログやチケットに転載しない。

| 調査結果 | 次の操作 | 解消の確認 |
| --- | --- | --- |
| `NO_INPUT` または想定日に未処理 | 配置の予定がなければ対応不要。予定ありなら配置日の誤り、承認名と直下のキーを確認。定時処理済みの日は配置後に手動起動する。 | 未配置は正常終了、手動起動時は対象日と履歴が一致。 |
| Scheduler 配送異常、タスク起動失敗 | 最大1時間・再試行2回。専用 DLQ（保持14日）、起動ロール、タスク定義、イメージ、通信を確認。既存タスク・再試行がなく、未起動なら原因解消後に配置日とキーを明示して手動起動する。 | 新規の要求 ID で取込と出力が完了。 |
| 形式・レイアウト・未承認・取得エラー | `ERROR_LOCATION`、`ERROR_REASON` とハッシュ、対象セル、サイズ・権限を確認。入力不変で形式異常なら再試行しない。承認済み原本や対応実装の準備後、次の定時処理と二重にならないよう実行日を確認する。 | 旧公開版を維持。是正後、承認内容と新しい成功履歴が一致。 |
| `DUPLICATE`、旧版の遅着、競合 | 重複は正常終了、読込0・ファイルスキップ1・版 ID は null。SHA-256 が同じ元の成功履歴を探す。最大改訂順以下の未取込原本は `FAILED` のまま保留。競合時は先行完了後に必要な新版だけを再判定。 | 公開世代・既存の食事・出力に意図しない変更がない。元の出力が未完了なら元の成功 ID で再送。 |
| 取込途中の異常停止・停止状態不明 | 実行中なら待つ。停止済みで未公開、履歴 `FAILED`、処理権解放済みなら原因解消後に[取込を再実行](#取込を再実行する)。部分登録した版を使い回さない。 | 公開前の失敗で旧版が維持され、新しい取込 ID で1度だけ公開・出力される。 |
| 出力の起動・実行失敗、タイムアウト | DB の成功と対象版、ECS 停止、転送先と実行履歴を確認。公開済みなら未完の出力だけを再送。重複や未公開の ID は指定不可。 | 公開世代・食事履歴は不変。対象版の4表の読取まで成功。 |

強制終了で `RUNNING` や `ACTIVE_IMPORT_ID` が残れば受付と手動投入を止める。運用責任者と DB 担当がタスク終了、処理権の所有者、公開先と未公開状態を確認する。自動解除や専用の解除コマンドはない。承認した保守作業でのみ [fail の取引境界](../ha-business/src/main/java/jp/co/ha/business/food/service/FoodImportService.java)に従い、管理行をロックして当該実行中履歴を終了日時・件数・理由付きで失敗確定し、該当する未公開版だけを `STAGING` から `FAILED` にし、同じ取込 ID の処理権だけを解放する。対象不一致ならロールバックする。Spring Batch 管理表の強制成功、履歴の削除、一括解除は行わない。

### 取込を再実行する

dev では承認済みの 01_applications の dev ルートで実行する。対象の AWS アカウント、タスク定義、配置日、原本と現在の取込状態を確認する。以下は Bash、AWS CLI、Python 3 を使う例。まず共通の起動関数を読み込む。引数の JSON は ECS のコマンド指定にだけ使う。

```bash
config=$(terraform output -json nutrition_import)
run_nutrition_task() {
  local args
  args=$(python3 -c '
import json, sys
config = json.load(sys.stdin)
task, name, *command = sys.argv[1:]
print(json.dumps({
    "cluster": config["cluster_arn"], "launchType": "FARGATE", "count": 1,
    "taskDefinition": config[task], "networkConfiguration": config["network_configuration"],
    "overrides": {"containerOverrides": [{"name": name, "command": command}]}
}))
' "$@" <<<"$config") || return 1
  aws ecs run-task --region ap-northeast-1 --cli-input-json "$args" \
    --query '{tasks:tasks[].taskArn,failures:failures[].reason}'
}
```

取込が必要な場合だけ、例の配置日・承認名・失敗した取込 ID を置き換える。未起動・未配置の場合は末尾の `retryOf=40` を外す。新規公開時に分析連携まで行う。

```bash
day=20261222
key="foods/import/$day/20260327-mxt_kagsei-mext-000029402_02.xlsx"
request=$(python3 -c 'import uuid; print(uuid.uuid4())')
run_nutrition_task import_task_arn NutritionImportContainer \
  --spring.batch.job.name=nutritionImportBatchJob "run.id=$request" "requestId=$request" \
  "targetDate=$day" "objectKey=$key" export=true retryOf=40
```

起動応答の `failures` が空で、タスク ARN が1件であることを確認する。ECS の停止と終了コード、要求 ID から引いた履歴の `RETRY_OF`、新しい実行・取込 ID、公開と分析出力を照合する。local は `bash ha-batch/docker/nutrition_jobset.sh local "$day" retry-02 "$key" 40`。未起動時は末尾の ID を外す。

### 出力だけを再送する

**同じ配置日の4ファイルは指定した版で上書きされる。** 取込履歴が `PUBLISHED` なら版が `ARCHIVED` でも再送できる。同日の最新の出力を差し戻さないよう、分析担当と対象の成功取込 ID・版・配置日を確認し、分析の読取と同日出力を止める。読取権限、KMS、書込条件、並行更新の原因を解消する。

dev は[共通の起動関数](#取込を再実行する)だけを読み込み、下記の 41 を元の成功取込 ID に置き換える。対象版と配置日は DB から復元する。

```bash
run_nutrition_task export_task_arn NutritionExportContainer \
  --spring.batch.job.name=nutritionExportBatchJob "run.id=$(python3 -c 'import uuid; print(uuid.uuid4())')" importId=41
```

起動失敗がなく、タスクが1件だけ起動し正常終了したことを確認する。local は `bash ha-batch/docker/nutrition_export.sh --importId 41`。[出力の正常終了と読取](#分析出力を照合する)を確認してから分析を再開する。再配置や取込のやり直しは不要。

## 訂正版と出典を更新する

1. 新たな原本と正誤表を手動取得し、差分、シート・見出し・単位・記号、群別・状態別件数、原表更新日と同日訂正順を再調査する。公開済み最大の組より新しいことを確認する。同じ更新日の訂正は順を上げる。
2. 開発担当が[版の定義](../ha-batch/src/main/java/jp/co/ha/batch/nutrition/FoodTableRevision.java)、[承認済み原本](../ha-batch/src/main/java/jp/co/ha/batch/nutrition/NutritionImportConfig.java)、[レイアウト](../ha-batch/src/main/java/jp/co/ha/batch/nutrition/FoodTableLayout.java)、サイズ上限と [source-url](../ha-batch/src/main/resources/application.yml) を確認し、必要な定義・試験・設計を更新する。現状の承認原本は1種。新版は配置だけでは受理されない。改名時には Terraform の `nutrition_file` と IAM の対象キーと存在確認の条件も更新する。
3. 原本試験、手計算、訂正・障害・遅着の試験を行い、承認後に配布と受付の切替を行う。原本を配置して公開版と分析結果を再照合する。版ごとの出典・訂正日・URL を保持し、換算と集計では算出したことを表示する。過去の食事の値と出典は旧版のまま。既存明細の重量修正は保存版、新規選択・再利用は現行版で確認する。

## 旧版に復旧する

公開した内容に問題がある場合の例外作業。**再配置では復旧できない。** 取込・出力と利用者の更新を止めて実行中の処理がないことを確認し、バックアップ、影響範囲、復旧先の承認を得る。公開前の失敗や連携だけの障害には使わない。

1. DB 担当が[照合 SQL](#取込結果と公開版を照合する)で現在版と戻し先の両方を検証する。戻し先は履歴 `PUBLISHED`、版 `ARCHIVED` の成功版。取込 ID、版 ID、原本、件数、代表値、出典、公開世代と最大改訂順を記録する。成功版がなければ中止し、修正版の承認に進む。
2. 同じ DB セッションで `@current_id`、`@restore_id` にそれぞれ現在と戻し先の**版 ID**、`@generation` に確認した世代を設定する。下記を一文ずつ実行する。最初の照会が想定の1行でない、更新が各1行でない、例外や競合がある場合は直ちに `ROLLBACK` して中止する。

```sql
START TRANSACTION;
SELECT VERSION_ID, GENERATION, MAX_UPDATED_ON, MAX_CORRECTION_NO
FROM FOOD_PUBLICATION
WHERE PUBLICATION_ID = 1 AND VERSION_ID = @current_id
  AND GENERATION = @generation AND ACTIVE_IMPORT_ID IS NULL FOR UPDATE;

UPDATE FOOD_VERSION SET VERSION_STATUS = 'ARCHIVED'
WHERE VERSION_ID = @current_id AND VERSION_STATUS = 'PUBLISHED';

UPDATE FOOD_VERSION SET VERSION_STATUS = 'PUBLISHED'
WHERE VERSION_ID = @restore_id AND VERSION_STATUS = 'ARCHIVED';

UPDATE FOOD_PUBLICATION SET VERSION_ID = @restore_id, GENERATION = GENERATION + 1
WHERE PUBLICATION_ID = 1 AND VERSION_ID = @current_id
  AND GENERATION = @generation AND ACTIVE_IMPORT_ID IS NULL;
```

3. 同じ取引内で再照合し、公開が戻し先1版のみ、元の版が `ARCHIVED`、世代が1増加、最大改訂順と取込成功履歴が不変なら `COMMIT`、それ以外は `ROLLBACK`。取込履歴、原本、版別データ、食事を削除・再計算しない。
4. 検索と新規選択は復旧先、既存食事は各保存版のままと確認する。分析出力は自動で戻らない。必要な場合だけ配置日を確認して成功取込 ID で再送する。承認記録、理由、前後の版・世代・件数、時刻、確認結果を記録して受付を再開する。次回訂正でも最大改訂順を引き下げない。
