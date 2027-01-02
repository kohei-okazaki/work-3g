# 食品成分表の更新・復旧手順

[要件と担当範囲](content/01_requirements/要件トレーサビリティ.md#食品と栄養管理) ・ [業務と出典](content/02_basic-design/07_common/食品と栄養管理.md) ・ [取込の処理フロー](content/03_design/03_batch/設計書_3.12.栄養情報取込バッチ.md#処理フロー) ・ [定時起動の検証記録](content/04_plans/1417/tasks.md)

**障害時は[取込結果](#取込結果とマスタを照合する)と[日次の実行結果](#分析出力を照合する)を別々に確認する。** 取込の再実行では同じ内容でも4表が更新される。出力だけの失敗なら[食品4表だけを再送](#出力だけを再送する)する。処理中・停止不明なら再投入しない。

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
| local の手動取込 | [Compose と設定バケットの準備](../ha-tools/docker/README.md#栄養情報の原本を-s3-に配置する)が必要。原本と分析出力は S3。配置後に [nutrition_import.sh](../ha-batch/README.md#栄養情報の取込と分析出力) を直接実行する。 |
| 承認済み dev | [01_applications の準備](../ha-infra/terraform/README.md#食品成分表の自動取込)に従う。既定は未構成。基盤担当が dev ルートで `terraform output -json nutrition_import` を確認し、対象アカウント・東京リージョン、`enabled=true`、`bucket`、`key_pattern`、`kms_key_arn`、`schedule_arn`、`schedule_expression`、`daily_schedule_arn`、`daily_schedule_expression`、`timezone`、`cluster_arn`、`import_task_arn`、`export_task_arn`、`log_group`、`dlq_url` を照合する。`terraform output -json batch_schedules` で日次の受付を別に確認する。取込の出力なし・不一致・停止中は配置しない。 |

- DB は [V1.0.19](../ha-db/src/main/resources/db/migration/V1.0.19__food_import_fixed_key.sql) 以降。取込と出力の専用タスクの配布版、RDS 接続、監視と SNS → Amazon Q → 専用 Slack の通知経路を確認する。取込が `cron(0 1 * * ? *)`、日次分析が既定の `cron(0 2 * * ? *)`、`Asia/Tokyo` で有効なことを確認する。既存処理の完了と配置前のマスタ件数・同日出力の有無を確認する。
- [配置ロール](../ha-infra/terraform/01_applications/modules/nutrition.tf)は対象入力キーの `s3:PutObject` と指定鍵の `kms:GenerateDataKey`。単一 PUT、指定 KMS 鍵の ARN、S3 経由・対象オブジェクトの暗号化コンテキストに限定。公開 ACL は付けない。[SSE-KMS の権限](https://docs.aws.amazon.com/AmazonS3/latest/userguide/UsingKMSEncryption.html)に従い、読取担当には対象の `s3:GetObject` と `kms:Decrypt` が必要。取込は原本の一覧・読取。日次分析は食品4キーの一覧・読取・条件付き書込、既存4キーの書込と通知を許可する。
- 配置担当が閲覧権限を持たない場合、運用担当が実行履歴・ログ・通知・DB を照合する。再実行は対象クラスターとタスク定義への `ecs:RunTask`、対象の実行・タスクロールへの `iam:PassRole`、状況確認には `ecs:DescribeTasks` が必要。AWS 反映、上書き、障害注入、DB 復旧は承認された対象と時間内に限る。

## dev に手動配置する

原本ディレクトリで `BUCKET`、`KMS_KEY_ARN` に確認済みの値を設定する。現行の既定配置先は `s3://healthinfo-app-dev/foods/import/20260327-mxt_kagsei-mext-000029402_02.xlsx`。出力の `key_pattern` と一致することを確認する。ファイル名先頭の日付は訂正日。日付別のフォルダや毎日の再配置は不要。同一キーの偶発的な上書きを避けるため、新規配置の例では [If-None-Match](https://docs.aws.amazon.com/AmazonS3/latest/userguide/conditional-writes.html) を指定する。

```bash
key="foods/import/$file"
aws s3api put-object --region ap-northeast-1 --bucket "$BUCKET" \
  --key "$key" --body "$file" --if-none-match '*' \
  --server-side-encryption aws:kms --ssekms-key-id "$KMS_KEY_ARN"
```

条件不成立なら既存処理を調査する。**処理完了まで同じキーを変更しない。** バッチは取得時点の現行オブジェクトを読む。配置した時点では起動しない。

[EventBridge Scheduler](../ha-infra/terraform/01_applications/modules/nutrition_events.tf) の既定は毎日 **01:00（日本時間）** に ECS タスクで `nutritionImportBatchJob` を直接起動する設定。毎回固定キーの原本を検証し、同じ内容でも4表を全件洗い替えする。未配置時は `NO_INPUT` で異常終了し、既存の監視経路で Slack に通知する。原本を配置後、必要に応じて[手動起動](#取込を再実行する)する。

[日次の受付](../ha-infra/terraform/README.md#dev-バッチの定期実行)を有効にした場合、既定 02:00 に別の ECS タスクで `dailyAnalysisJobSet` を起動する。原本の有無にかかわらず先行4ジョブの正常終了後、食品を出力する。取込の完了待ちは行わない。更新が抽出に間に合わなければ、更新後に必要な日付の食品4表を再送する。

## 取込結果とマスタを照合する

[ジョブの照会 SQL](content/03_design/03_batch/設計書_3.12.栄養情報取込バッチ.md#結果と再開)でログの `requestId`（UUID）・`jobExecutionId`、開始・終了日時、バケット・キー、ハッシュを照合する。初回と再取込ともにジョブが `COMPLETED`、履歴が `SUCCESS`、読込＝登録＝2,538、除外13、エラー0になる。未配置時は取込履歴を作成しない。ログに `NO_INPUT` があり、Spring Batch の実行状態が `FAILED`、終了コードが非ゼロであることを確認する。後続の取込を止めた状態で次の件数が順に18、2,538、53、134,514であることを確認する。

```sql
SELECT (SELECT COUNT(*) FROM FOOD_CATEGORY_MT) AS categories,
       (SELECT COUNT(*) FROM FOOD_MT) AS foods,
       (SELECT COUNT(*) FROM NUTRIENT_MT) AS nutrients,
       (SELECT COUNT(*) FROM FOOD_NUTRITION_MT) AS amounts;
```

## 分析出力を照合する

`dailyNutritionJob` の対象日・実行 ID でログを追う。以下の `20261222` を出力対象日に置き換える。取込日と出力対象日は異なる場合がある。改名前の履歴は旧ジョブ名のまま残るため、当時の実行を調べる場合は SQL の `JOB_NAME` に `nutritionExportBatchJob` を指定する。

```sql
SELECT E.JOB_EXECUTION_ID, E.STATUS, E.START_TIME, E.END_TIME, R.PARAMETER_VALUE AS RUN_ID
FROM BATCH_JOB_EXECUTION E
JOIN BATCH_JOB_INSTANCE I ON I.JOB_INSTANCE_ID = E.JOB_INSTANCE_ID
JOIN BATCH_JOB_EXECUTION_PARAMS A ON A.JOB_EXECUTION_ID = E.JOB_EXECUTION_ID
JOIN BATCH_JOB_EXECUTION_PARAMS R ON R.JOB_EXECUTION_ID = E.JOB_EXECUTION_ID
WHERE I.JOB_NAME = 'dailyNutritionJob' AND A.PARAMETER_NAME = 'd'
  AND A.PARAMETER_VALUE = '20261222' AND R.PARAMETER_NAME = 'run.id'
ORDER BY E.JOB_EXECUTION_ID DESC;
```

- `COMPLETED`、ログの `EXPORTED`（転送あり）または `VERIFIED`（全件一致）、ECS の終了コード0 を確認する。ログの出力先・件数を DB と突き合わせる。
- 同じバケットの `analysis/YYYYMMDD/` 直下に `food_category.csv.gz`、`food.csv.gz`、`nutrient.csv.gz`、`food_nutrition.csv.gz` があることを確認する。初回のデータ行数は上記の物理件数と同じ。CSV 内の改行を考慮し、[分析側の読取例](content/03_design/03_batch/設計書_3.13.日次栄養情報データ分析連携バッチ.md#分析側での参照)で出力対象日 を指定し、主キーと参照、`01039` の `FIB-` が推定 1.3000 g であることを確認する。
- 4表の更新中は混在し得る。欠落・列違い・件数不一致・読取拒否なら分析を保留する。キーが同日の他の成功取込で置き換わっていないか確認する。

## 障害時の判断

先に[実行履歴と通知の対照表](content/03_design/03_batch/設計書_3.12.栄養情報取込バッチ.md#停止通知復旧)を確認する。通知がなくても実行履歴、ECS の停止理由、CloudWatch アラームと DLQ を確認する。アラーム名で配送とタスク異常を切り分け、発生時刻から ECS タスクとログをたどる。実行入力・例外本文・認証情報・個人の記録を共有ログやチケットに転載しない。

| 調査結果 | 次の操作 | 解消の確認 |
| --- | --- | --- |
| `NO_INPUT` | バケットと `foods/import/` 直下の承認名を確認する。未配置なら承認原本を配置し、他の起動と重ならない時刻に再実行する。 | 失敗時はマスタを維持し、dev は Slack 通知を確認する。再実行時は新しい UUID の成功履歴と件数を照合する。 |
| Scheduler 配送異常、タスク起動失敗 | 最大1時間・再試行2回。専用 DLQ（保持14日）、起動ロール、タスク定義、通信を確認する。既存タスク・再試行がなく、未起動なら原因解消後に該当ジョブを手動起動する。対象日は日次分析に指定する。 | 取込と日次の各実行結果を照合する。 |
| 形式・レイアウト・未承認・取得エラー | `ERROR_LOCATION`、`ERROR_REASON` とハッシュ、対象セル、サイズ・権限を確認。入力不変で形式異常なら再試行しない。承認済み原本や対応実装の準備後、次の定時処理と二重にならないよう実行日を確認する。 | 旧マスタを維持。是正後、承認内容と新しい成功履歴が一致。 |
| 取込競合 | 先行処理の完了を確認し、再実行の要否を判断する。 | 実行記録と物理件数を照合する。 |
| 取込途中の異常停止・停止状態不明 | 実行中なら待つ。停止済みで履歴 `FAILED`、実行中0件なら原因解消後に[取込を再実行](#取込を再実行する)。 | 更新前の4表が維持され、再実行で新しい取込履歴が作られる。 |
| 出力の起動・実行失敗、タイムアウト | ECS 停止と実行履歴を確認。未登録なら先に初回取込を完了する。先行4ジョブが完了済みなら食品だけを再送する。 | 現在の内容の4表を読み取れる。出力によるマスタや食事履歴の変更はない。 |

強制終了で新規の `RUNNING` が残った場合、両スケジュールと手動投入を停止し、運用責任者と DB 担当がジョブ・タスクの停止と未確定取引の解消を確認する。マスタと直前の成功記録を照合し、退避と明示承認後、該当する取込 ID かつ `RUNNING` の1行だけを終了時刻・原因付きの `FAILED` に変更する。更新件数・実行中0件を確認後に再試行する。不明な場合は再開しない。

### 取込を再実行する

dev では承認済みの 01_applications の dev ルートで実行する。対象の AWS アカウント、タスク定義、固定キー、原本と現在の取込状態を確認する。以下は Bash、AWS CLI、Python 3 を使う例。まず共通の起動関数を読み込む。引数の JSON は ECS のコマンド指定にだけ使う。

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

承認名と固定キーはジョブが決定する。手動の `run.id` は毎回新しく生成する。履歴の `REQUEST_ID` はジョブ内で別途発行する。

```bash
run_nutrition_task import_task_arn NutritionImportContainer \
  --spring.batch.job.name=nutritionImportBatchJob "run.id=$(python3 -c 'import uuid; print(uuid.uuid4())')"
```

起動応答の `failures` が空で、タスク ARN が1件であることを確認する。ECS の停止と終了コード、ログと DB の要求 ID・取込 ID・物理件数を照合する。local は `bash ha-batch/docker/nutrition_import.sh`。取込だけでは分析ファイルは更新されない。

### 出力だけを再送する

シェル名の変更に伴って local のロックファイル名も変わる。切替時は旧シェルの終了を確認してから新シェルを起動する。

**指定した処理対象日の4ファイルを実行時のマスタで揃える。** 過去日に実行すると、その日の保存内容も現在の内容に変わる。担当者と対象日・現在の内容を確認し、読取と同日出力を止め、権限、KMS、書込条件や並行更新の問題を解消する。

dev は [共通の起動関数](#取込を再実行する) を読み込み、対象日を指定する。

```bash
day=20261222
run_nutrition_task export_task_arn NutritionExportContainer \
  --spring.batch.job.name=dailyNutritionJob "d=$day" "run.id=$(python3 -c 'import uuid; print(uuid.uuid4())')"
```

local は `bash ha-batch/docker/daily_analysis_nutrition.sh 20261222`。先行4ジョブを含めて日次全体をやり直すときは、dev の上記ジョブ名を `dailyAnalysisJobSet` に変更する。local は `bash ha-batch/docker/daily_analysis_jobset.sh 20261222`。先行4ジョブのファイルと通知も再送される。終了コードと[転送結果](#分析出力を照合する)を確認してから分析を再開する。

## 訂正版と出典を更新する

1. 新原本・正誤表を取得し、見出し・単位・記号、群別・状態別件数、原表更新日・同日訂正順、差異を記録する。
2. 開発担当が[版の定義](../ha-batch/src/main/java/jp/co/ha/batch/nutrition/FoodTableRevision.java)、[承認済み原本](../ha-batch/src/main/java/jp/co/ha/batch/nutrition/NutritionImportConfig.java)、[レイアウト](../ha-batch/src/main/java/jp/co/ha/batch/nutrition/FoodTableLayout.java)、サイズ上限と [source-url](../ha-batch/src/main/resources/application.yml) を確認し、必要な定義・試験・設計を更新する。現状の承認原本は1種。新版は配置だけでは受理されない。改名時には Terraform の `nutrition_file` と IAM の対象キーと存在確認の条件も更新する。
3. 原本試験、手計算、訂正・障害試験を行い、承認後に切り替える。配置後は本表の出典・件数と分析結果を再照合する。

## データ移行と切替

### 固定キーへの移行（V1.0.19）

1. 定時・手動の取込を停止し、処理中のタスクと再配送が残っていないことを確認する。既存の配置日の保管要否を確認し、DB と Flyway 履歴を退避する。配置日の復元には退避データが必要になる。
2. 承認後に [V1.0.19](../ha-db/src/main/resources/db/migration/V1.0.19__food_import_fixed_key.sql) と対応する配布物を一緒に切り替える。`FOOD_IMPORT_HISTORY` の `TARGET_DATE` 列がなくなり、履歴件数、既存の `IMPORT_ID`・`REQUEST_ID` と一意制約が維持されることを確認する。
3. S3 と KMS の権限を固定キーに合わせ、[配置手順](#dev-に手動配置する)に従って承認原本を置く。旧日付別キーは自動削除しない。初回の定期実行と重ならない時間に手動実行し、ログ・履歴・4表の件数を照合する。次の定期実行の時間と日次抽出への影響を確認する。切戻し時はタスクを止め、退避した DB と旧配布物・権限を組み合わせて復旧する。

### 旧構成から食事スナップショットへの移行（V1.0.17）

1. 旧アプリの再起動を防ぎ、取込・出力の Scheduler、手動起動、分析、API、Dashboard、外部連携を停止する。ECS タスク、実行中ジョブ、更新取引、旧処理権が残る場合は中止する。
2. V1.0.16 適用済みの DB を Flyway 履歴ごと退避し、隔離環境で復元を確認する。原本と同日出力も必要に応じて別保管する。旧公開先、4表の件数、削除済みを含む食事・明細・成分・お気に入り・取込履歴の件数と、明細別摂取量・日週月の集計を退避環境で照合可能にする。個別の健康データをログに残さない。
3. 承認後に単一の移行実行元から [V1.0.17](../ha-db/src/main/resources/db/migration/V1.0.17__meal_snapshot.sql) を適用する。旧参照先から食品群・基準重量・基準成分・出典・登録名を補完し、件数と成分値を照合してから旧参照と不要な表を除く。現行4表は旧公開先のものだけ残す。未取込なら空のまま移行する。
4. 移行後の件数、全明細の未丸め摂取量、代表日の合計・単位・PFC、廃止食品の名称と重量変更、所有者の分離を退避環境と照合する。旧アプリは接続させない。新 API・Dashboard・バッチ・分析側と外部クライアントをまとめて切り替える。旧下書きは破棄して詳細を再取得し、追加分の確認値を送る。
5. 必要な場合は承認原本を初回取込し、単独出力で4表の件数と分析読取りを確認する。旧 CSV は新読取処理の対象外。過去の内容を保持する場合は退避した旧形式と旧読取環境を使う。再送はその日のファイルを現在の内容に置き換えるため、必要な日を承認後に限り再出力する。検証後に外部受付と定時起動を再開する。

## 復旧する

- 移行エラー・照合不一致は受付停止を継続する。[MySQL の DDL は暗黙コミットを伴う](https://dev.mysql.com/doc/refman/9.7/en/implicit-commit.html)。途中からの再実行や履歴の書換えを避け、承認後に DB 全体と Flyway 履歴を移行前バックアップから復元し、旧アプリと組み合わせて照合する。再開後の書込みがあれば差分保全と再反映手順を決めるまで復元しない。
- 通常の取込失敗では更新前の4表が残る。失敗工程を直して再実行する。誤った原本が正常取込済みなら停止・退避後に、正しい原本を承認対象にした配布物と設定を用意し、全件取込で復旧する。既存食事を自動補正しない。影響した日付の分析出力は個別に再送する。
