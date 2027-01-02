# Terraform構成・設定の補足

[HTTPS 移行の実行順](README.md#https-移行の実行順) · [新旧構成と環境別の通信表](../../ha-docs/content/04_plans/1293/plan.md) · [月額の比較](../../ha-docs/content/04_plans/1293/cost.md)

## 公開設定の入力と観測点

[dev 入力](01_applications/environments/dev/variables.tf) → [子への引き渡し](01_applications/environments/dev/main.tf) → [判定](01_applications/modules/variables.tf) → [出力](01_applications/environments/dev/outputs.tf)の順で照合する。以下は既存環境の変更点。実値を含む出力一式を証跡にしない。

| 設定 | 検証する出力と不変条件 |
| --- | --- |
| `public_zone_id` と `environment_domain` | 両方空または両方設定。後者なら `public_fqdns` に dashboard・root_api・api・root_front。名前は DNS 公開の証拠にならない。メール URL と管理 API の Origin が変わるためタスク定義も確認 |
| `enable_public_certificates` と両 `existing_*_certificate_arn` | `alb_certificate_arn` は東京、`cloudfront_certificate_arn` は米国東部。新規発行分は DNS 検証完了後、既存 ARN は利用者が適用前に確認。入口の停止中も維持 |
| `enable_public_alb`、`alb_ingress_cidrs` | `public_alb_enabled`、`alb_dns_name`、`target_group_arns` を確認。ON は Dashboard 必須。OFF では順に false・null・空マップ。null のルート出力は省略される |
| `root_api_allowed_cidrs`、`enable_public_api` と `api_allowed_cidrs` | 管理 API は送信元指定時のみ、一般 API は有効かつ送信元指定時のみ TG を追加。旧 `api_public_allowed_cidr`、`root_api_public_allowed_cidr`、`track_public_allowed_cidr` は非空を拒否する互換入力。旧 CIDR 出力・タスク公開 URL コマンドは廃止 |
| `enable_root_front` | `root_front_bucket_name`、`root_front_kms_key_arn`、`root_front_distribution_id`、`root_front_distribution_domain` を配布先と照合。`root_front_url` は CORS 用で配布を示さない |
| `publish_alb_dns`、`publish_root_front_dns` | `public_endpoints` は作成した Alias の URL のみ。ALB は A、画面は A・AAAA。ALB と画面の公開は独立。TG の正常性と DNS の伝播は別に確認 |
| `bootstrap_ecs_services`、4 個の希望数、`image_tag` | 初回だけ既存参照を省く。通常更新は各サービスが参照するイメージを継承。Batch はタグを明示し、配布先の `batch_task_definition_arn` と `batch_run_command` を更新 |

[切替時のモック検査](../../ha-docs/content/04_plans/1293/verification.md#terraform-と静的生成)では、管理画面と管理 API を有効にした例で ALB 関連の 16 資源を確認した。実際の数は公開対象、Alias と CIDR 分割数で異なる。DNS と ALB を別々に切り替える場合、Alias は DNS 操作時だけ増減する。

### dev 設定例の検証

リポジトリルートから Terraform 1.17.3 と Bash で実行する。AWS 認証情報、実 tfvars や backend 設定は不要。Provider 6.75.0 の入手先を用意する。

```bash
bash ha-infra/terraform/01_applications/modules/tests/dev_example.sh
```

[設定例の試験](01_applications/modules/tests/dev_example.sh)は一時ディレクトリで dev と子モジュールの .tf、[設定例](01_applications/environments/dev/terraform.tfvars.example)だけを使う。送信先には試験専用の CIDR を与え、公開例のコメントからドメイン・許可元を取り込む。既存の [2 リージョンのモック](01_applications/modules/tests/public_alb.tftest.hcl)を再利用し、非公開初回から再開・DNS 復旧まで独立した plan 9 件の成功を確認する。実際の遷移に伴う置換の有無は上記の差分検査と実環境の plan で別途判定する。

## 管理画面の生成物と CloudFront Function の検証

Node.js 26.15.1、npm 12.2.3 と管理画面の依存パッケージを準備し、リポジトリルートで実行する。[配信設定テスト](01_applications/modules/tests/root_front.tftest.hcl)が生成したローカルモックの Function と S3 ポリシーを[生成物テスト](01_applications/modules/tests/root_front_routes.mjs)に渡す。外部から取得した JSON や実 State は使わない。

```bash
(
  set -euo pipefail
  API_BASE_URL=https://root-api.dev.example.com/api/root/ npm --prefix ha-root-front run generate:dev
  src=ha-infra/terraform/01_applications/modules
  work=$(mktemp -d)
  mkdir "$work/tests"
  cp "$src"/*.tf "$work/"
  cp "$src"/tests/root_front.tftest.hcl "$work/tests/"
  terraform -chdir="$work" init -backend=false -input=false
  terraform -chdir="$work" test -verbose -json | node "$src/tests/root_front_routes.mjs"
)
```

画面追加時は Nuxt の実効パスと生成物を調べ、静的画面は `local.root_front_pages`、動的画面は Function の判定とテストを更新する。未定義のパス、欠落した JS・CSS、S3 が拒否したキーを一律に HTML へ置換しない。

## 作成する主なリソース

- ネットワーク
  - VPC / Internet Gateway
  - public app subnet / private DB subnet（それぞれ `az_count` 個、既定は2）
  - public app subnet / private DB subnet用のルートテーブルと関連付け
  - ECSタスク、RDS、有効時の踏み台EC2用のSecurity Groupと通信ルール
- コンテナ実行環境
  - ECS Cluster
  - `ha-dashboard` ECS Fargate service / task definition
  - `ha-api` ECS Fargate service / task definition
  - `ha-root-api` ECS Fargate service / task definition
  - `ha-track` ECS Fargate service / task definition
  - `ha-batch` 単発実行用ECS Fargate task definition
  - 各ECSタスク用CloudWatch Logs log group
- サービスディスカバリ
  - Cloud Map private DNS namespace
  - `ha-api` / `ha-root-api` / `ha-track` 用Cloud Map service（管理 API のサービス検出名は `ha-root` を維持）
- [公開証明書](README.md#公開証明書の準備)（任意）
  - 東京の ALB 用と米国東部（バージニア北部）の CloudFront 用 ACM 証明書。既存 ARN 指定時はその側の発行を省く。
  - 既存の Route 53 公開ゾーンに新規発行分の検証 CNAME を作成。証明書と検証レコードは ALB 停止中も維持する。
- [共有 ALB](README.md#共有-alb-の切り替え)（任意）
  - 公開サブネット 2 AZ 以上に最大 1 台。Host・接続元・パスを 80 と 443 の両方で照合し、対象ごとに IP 型 TG を用意する。公開 A Alias は `publish_alb_dns` で追加する。
  - ALB から Dashboard へは HTTP 80、一般 API へは HTTP 8081、管理 API へは HTTP 8082。両 API の Cloud Map 用ポートは 80 を維持する。Dashboard のメール URL と管理画面の許可オリジンは `environment_domain` から導出し、ALB の稼働状態に依存しない。
  - `public_alb_enabled` は作成状態、`public_fqdns` は設定名、`public_endpoints` は公開 Alias のある URL を示す。停止中にタスク IP を出力することはない。
- [管理画面の HTTPS 配信](README.md#管理画面の-https-配信)（任意）
  - `enable_root_front` で専用の非公開 S3、KMS、CloudFront、OAC、レスポンスヘッダー、画面 URL 補完用の Function を作成する。ALB とは別に `publish_root_front_dns` で A・AAAA Alias を公開する。
  - `root_front_url` は管理 API の許可オリジン、`root_front_distribution_domain` は公開前の確認先。配布先は `root_front_bucket_name`、暗号化鍵は `root_front_kms_key_arn`、キャッシュ無効化先は `root_front_distribution_id`。
- コンテナイメージ
  - `ha-dashboard` / `ha-api` / `ha-root-api` / `ha-track` / `ha-batch` 用ECR repository
  - 各ECR repositoryの未タグイメージをpushから1日後に削除するLifecycle Policy
- データストア・キュー
  - RDS MySQL（`db_engine_version` の既定値は `9.7.4` LTS）とDB subnet group
  - `health_info_<環境名>` DynamoDB table（On-demand / server-side encryption有効）
  - `healthinfo-app-<環境名>` アプリデータ用S3 bucket（ACL無効 / public access block / server-side encryption有効）
  - API通信ログ用SQS FIFO queue（SQS managed server-side encryption有効）
- 月次健康情報分析・通知
  - S3 Object Created eventを受け取るEventBridge ruleと配信失敗用SQS DLQ
  - `<プロジェクト名>-<環境名>-healthinfo-analysis` Step Functions Standard workflow
  - Glue Data CatalogのCSV tableとAthena workgroup
  - Athena query結果用S3 prefixと7日保持のLifecycle rule
  - SNSとAmazon Q Developer in chat applicationsを経由するSlack通知
- 運用・権限
  - `enable_bastion = true` のときだけ RDS 接続用の Amazon Linux 2023 踏み台、専用 IAM ロール・インスタンスプロファイル、通信ルールを作成する。無効時は踏み台の出力も省く。
  - 各ECSタスクのexecution role / task roleと必要なIAM policy

IAM権限はアプリケーションのAWS API呼び出しに合わせて定義する。
ECS execution roleは各タスクのECRリポジトリとCloudWatch Logsのログストリームだけを対象とし、
リソース指定に対応しない `ecr:GetAuthorizationToken` のみ `Resource = "*"` とする。
Parameter Storeはexecution roleが `ssm:GetParameters`、アプリのtask roleが `ssm:GetParameter` を使用し、
SQSのURL取得・送信はAPI通信ログ用キューに限定する。
通常の `ha-batch` のS3権限は `analysis/` と `monthly/healthinfo/` へのアップロードだけとし、
`ha-batch` / `ha-root-api`のSES権限は実際に呼び出す `ses:SendEmail` だけを許可する。
S3の `s3:PutObjectAcl` は、現在の `AwsS3Component` がアップロード時に
`bucket-owner-full-control` ACLを指定するため保持する。
既存SecureStringがカスタマー管理KMSキーを使用する可能性があるため、SSM経由に限定した復号権限も保持する。
RDS用Security GroupはMySQLの接続元だけを許可し、送信ルールは持たない（応答はステートフル追跡で許可される）。

アプリ基盤の[送信規則](01_applications/modules/security_groups.tf)は、[同じネットワークインターフェイスに付けた全グループの許可](https://docs.aws.amazon.com/vpc/latest/userguide/security-group-rules.html)を合わせて確認する。HTTPSの環境別CIDRは[HTTPS送信先の設定](README.md#https送信先の設定)を参照する。

| セキュリティグループ | 許可する送信 |
| --- | --- |
| `shared_db_client` | RDSのグループ宛てにTCP 3306 |
| `internal_app_client` | API・管理API・Trackのグループ宛てにそれぞれのHTTPポート。S3と `ecs`・`java` の宛先にTCP 443 |
| `track_task` | DynamoDB、S3と `ecs` の宛先にTCP 443 |
| `bastion` | RDS宛てにTCP 3306、パッケージ取得用のS3にTCP 80・443、`bastion` の宛先にTCP 443 |
| `public_alb` | 公開対象のタスク SG 宛てに Dashboard は TCP 80、一般 API は TCP 8081、管理 API は TCP 8082。監視も各転送先と同じポートを使う |
| `batch_client` | 送信ルールなし。Batch を識別するために付与する |
| `dashboard_ingress`、`api_task`、`root_api_task` | 送信ルールなし。Javaタスクは上記の共有グループから送信 |

[食品取込](README.md#食品成分表の自動取込)を構成した場合、通常 Batch と管理 API には `foods/*`、旧階層の `analysis/????????/foods/*`、新しい `analysis/YYYYMMDD/` 直下の食品 CSV 4種の操作を明示的に拒否する。取込・出力タスクの実行ロールは既存 Batch のイメージ、専用ログと DB パスワードを扱い、取込ロールは固定キー `foods/import/{承認済みファイル名}` の一覧と読取に限定する。日次分析ロールには日付直下の食品4キーに限定した一覧・読取・新規作成・ETag を使った更新、先行4キーの所有者用 ACL 付き書込と通知用 `slack_token` の読取を許可する。KMS は S3 経由で対象キーの暗号化コンテキストに限定する。原本の権限は出力用に付与しない。[IAM と暗号化条件](01_applications/modules/nutrition.tf)・[Scheduler の起動権限](01_applications/modules/nutrition_events.tf)を参照。

### 食品用イベントの検証

リポジトリルートで実行する。既存のテスト用ディレクトリと同様にバックエンドを使わず、[モック](01_applications/modules/tests/security.tftest.hcl)が生成した実際の定義を [Node の検証処理](01_applications/modules/tests/nutrition.mjs)に渡す。日本時間の定時起動、予定時刻の置換用引数、タスクロール・出力権限と ECS 停止監視を検査する。実 State や外部の JSON は使わない。

```bash
(
  set -euo pipefail
  src=ha-infra/terraform/01_applications/modules
  work=$(mktemp -d)
  mkdir "$work/tests"
  cp "$src"/*.tf "$work/"
  cp "$src/tests/security.tftest.hcl" "$work/tests/"
  terraform -chdir="$work" init -backend=false -input=false
  terraform -chdir="$work" test -filter=tests/security.tftest.hcl -verbose -json |
    node "$src/tests/nutrition.mjs"
)
```

### 基盤全体の検証

[アプリ基盤](01_applications/modules/tests/)と[分析基盤](02_analytics/modules/tests/)では、AWS Provider をモックして送信規則、暗号化と鍵の利用権限、希望数、配布済みタグ、分析のスキャン上限を検証する。アプリ基盤のテストは隔離したモック内で作成・更新・削除まで行う。[共有 ALB のテスト](01_applications/modules/tests/public_alb.tftest.hcl)で公開範囲、直接受信の禁止、停止・再開と配布済みイメージの維持を確認する。[dev のテスト](01_applications/modules/tests/dev_lifecycle.tftest.hcl)では RDS と KMS の置換、S3 の削除条件も検証する。リポジトリルートから Bash で実行する。

```bash
(
  set -eu
  for stack in 01_applications 02_analytics; do
    src=ha-infra/terraform/$stack/modules
    work=$(mktemp -d)
    cp "$src"/*.tf "$work/"
    mkdir "$work/tests"
    cp "$src"/tests/*.tftest.hcl "$work/tests/"
    terraform -chdir="$work" init -backend=false -input=false
    terraform -chdir="$work" test
  done
  python3 -B ha-infra/cd/test_deploy_ecs.py
)
```

分析対象S3データはIAMで直接アクセスし、Lake Formationで管理しない前提とする。
`lakeformation:GetDataAccess` は付与しないため、手動設定や別のIaCでも対象S3データをLake Formationに登録しない。
Step Functionsの `.sync` 連携で使うAthenaの監視・停止権限、Glueカタログ参照、
S3のmultipart操作権限、CloudWatch Logsのログ配信権限は、サービス内部の処理に必要なため保持する。

`ha-dashboard` / `ha-api` / `ha-root-api` / `ha-batch` は、同じRDS databaseを同じアプリ用DBユーザで参照する。
`ha-track` はRDSを使用せず、環境ごとのDynamoDB tableを使用する。

RDS のパスワードなどの SSM Parameter は既存のものを参照する。旧 S3 Website は Terraform 管理外で、新しい管理画面の配布先とは別に所有者の確認と閉鎖が必要。
devのJava 4サービスには、ECSタスク定義の `secrets` が既存の `db_app_password_parameter_name` のSecureStringを `SPRING_DATASOURCE_PASSWORD` として渡す。接続先とユーザー名はタスク定義の `environment` で `SPRING_DATASOURCE_URL` と `SPRING_DATASOURCE_USERNAME` に設定する。
アプリデータ用S3 bucketは `healthinfo-app-<app_env>` という名前でこのTerraformが作成する。`allow_dev_bucket_cleanup` は既定で無効。使い捨ての dev でのみ、[削除前に有効化](README.md#使い捨ての-dev-を選ぶ)するとバケットの削除時に中身も消える。

## 月次健康情報CSVのAthena分析・Slack通知

```mermaid
flowchart LR
    Batch["monthly_health_info_summary.sh"] -->|"monthly/healthinfo/year=YYYY/YYYYMM.csv.gz"| S3[("healthinfo-app-dev")]
    S3 --> EventBridge["EventBridge<br/>Object Created"]
    EventBridge --> SF["Step Functions Standard<br/>healthinfo-app-dev-healthinfo-analysis"]
    EventBridge -.->|"配信失敗"| DLQ["SQS DLQ"]
    SF -->|"StartQueryExecution.sync<br/>GetQueryResults"| Athena["Athena"]
    Glue["Glue Data Catalog"] -.-> Athena
    Athena --> Results[("S3<br/>monthly/athena-results/")]
    SF --> SNS["SNS"] --> Q["Amazon Q Developer"] --> Slack["Slack"]
```

Athena queryはEventBridgeが受け取った1ファイルだけを対象に `COUNT(*)` を実行する。空CSVは0件として処理し、Slackには健康情報の明細を送らず、件数・入力S3 key・Athena QueryExecutionId・結果prefixだけを通知する。

個人dev向けの既定値:

- Athena scan上限: 1 query当たり100 MiB
- Athena結果保持: 7日
- Step Functions log: `ERROR` のみ、実行データを含めず1日保持
- Amazon Q診断log: 無効
- アプリ基盤に S3・Athena 結果用の KMS キーを 1 本、分析基盤を作成する場合に SNS 用を 1 本作成する。Glue Crawler、Lambda、Athena Provisioned Capacity は作成しない。

AWSコンソールでAmazon QとSlack workspaceを認可し、channelへAmazon Qを招待してから `02_analytics/environments/dev/terraform.tfvars` に次を設定する。この構成ではSlack通知リソースも作成するため、両IDを指定する。

```hcl
slack_team_id    = "T0123456789"
slack_channel_id = "C0123456789"
```

現在の `MonthlyHealthInfoSummaryWriter` はS3 upload後に `slack.sendFile(...)` でもCSV.gzを送信するため、新経路を有効にすると通知が二重になる。新経路へ完全移行する場合は、動作確認後に既存のファイル送信を無効化する。

## Cloud Map の内部疎通

対象は dev の [Dashboard と Batch の内部経路](../../ha-docs/content/04_plans/1293/plan.md#no7-内部経路の照合結果)。[名前空間](01_applications/modules/cloud_map.tf)を `N` とする。既定は `healthinfo-app-dev.local`、[入力例](01_applications/environments/dev/terraform.tfvars.example)では `ha-project-dev.local`。既存環境の名前を例に合わせて変更しない。

1. **配布前**に [ECS のタスク定義](01_applications/modules/ecs.tf)と稼働リビジョンの接続先・ポート・SG を照合する。単発 Batch は下記の最新の起動例を使う。以前のコマンドやスケジュールに `batch_client` がなければ内部通信は拒否される。Track の `track_django_allowed_hosts` は空を推奨。追加名が必要な場合だけ `ha-track.N` の実名を含め、スキーム・ポート・空白なしでカンマ区切りにする。内部名の欠落と `*` は[変数検証](01_applications/modules/variables.tf)で停止する。
2. **ALB なし**で、対象の希望数が 1 以上、タスクが稼働し Cloud Map に登録されたことを確認する。承認済みの検証環境で Dashboard から `ha-api.N`、Batch から同名・`ha-root.N`・`ha-track.N` を名前解決する。例えば利用可能なら `getent ahostsv4 <内部名>` を使う。A レコードと実接続先が対象タスク ENI のプライベート IPv4 に一致し、宛先は TCP 80。公開 IP、ALB、プロキシ経由や HTTPS への転送なら停止。希望数 0 の未登録と通信拒否を区別する。
3. **監視**は Batch の `healthCheckBatchJob` 相当の GET を両 API の `/actuator/health/liveness` に送り、各 HTTP 200 と JSON の `status=UP` を確認する。Track は Batch から `GET /healthz` で 200・`ok`。この応答だけでは Host・署名・保存先の正常性を判定できない。Track には公開 Alias・ALB ターゲット・直接受信 CIDR がなく、[SG](01_applications/modules/security_groups.tf) で Batch 以外からの受信がないことも照合する。
4. **登録と連携**は書き込みが承認された隔離環境で合成データだけを使う。Dashboard とファイル取込の各登録が一般 API で 200・登録成功となることを確認する。Batch から [Track の契約](../../ha-docs/content/03_design/06_trackapi/openapi.yaml)どおりに送る。正しい Host と署名で 200・`result=0`、署名不一致・期限外で 401、未許可 Host で 400。拒否時に書き込みがないことを確認する。鍵、ヘッダー、本文、利用者 ID は記録しない。ALB の再開時も同じ宛先・結果が必要。

## ha-batch起動

`ha-batch` は常駐サービスではなく、ECS Fargateの単発タスクとして起動する。
[定期実行](README.md#dev-バッチの定期実行)を停止していても、配布済みの通常タスクは次の出力から起動できる。

```bash
export TF_DATA_DIR=/tmp/work/application
terraform -chdir=/home/cloudshell-user/01_applications/environments/dev output -raw batch_run_command
```

出力コマンドの `JOB_NAME` を実行対象のSpring Batch Job名へ変更する。
日付が必要なJobは、container overrideの `command` 配列へ `d=YYYYMMDD` または
`m=YYYYMM` を追加する。

主なJob名:

- `healthCheckBatchJob`
- `healthInfoFileRegistBatchJob`
- `monthlyHealthInfoSummaryBatchJob`
- `healthInfoMigrateBatchJob`
- `awsSqsImportBatchJob`
- `dataPurgeBatchJob`
- `dailyHealthInfoJob`
- `dailyUserJob`
- `dailyApiLogJob`
- `dailyBatchLogJob`
- `dailyAnalysisJobSet`（食品未構成時は `--ha-batch.daily.include-nutrition=false` と `d=YYYYMMDD` を追加）

手動実行では `scheduledTime` を付けず、毎回一意の文字列 `run.id` を使う。例として前月を再送するときの `BatchContainer` の `command` は `["--spring.batch.job.name=monthlyHealthInfoSummaryBatchJob","run.id=manual-20270101-01","m=202612"]`。健康情報連携・日次の子は `d=20261231` のように指定する。食品構成時の日次一括と食品の単独実行には [食品用起動関数](../../ha-docs/food-import.md#取込を再実行する)を使う。食品取込は `nutritionImportBatchJob` に新しい `run.id` だけを渡す。日次のタスク定義は `export_task_arn`、コンテナは `NutritionExportContainer`。通常バッチに食品の権限を追加しない。

## 定期実行の確認と障害対応

[既定の時刻と切替](README.md#dev-バッチの定期実行) ・ [排他と終了判定](../../ha-docs/content/03_design/00_共通仕様/バッチ共通処理.md#dev-の定期実行と排他) ・ [設定例](01_applications/environments/dev/terraform.tfvars.example)

| dev の変数 | 省略値・制約 |
| --- | --- |
| `batch_schedules` | 空の map。既定の8識別子だけ使用可能。各 `enabled` は false、`schedule_expression` は既定表に従う。 |
| `ai_health` | 省略時は生成停止。実通信・スタブ・予算・ログの設定は[記入例](README.md#dev-の-ai-健康分析)を参照。 |
| `nutrition_import` | null なら食品用資源なし。構成時の `enabled` は取込と配置権限に限定。`schedule_expression` は既定 01:00。配置ロール名と Slack のチーム・チャンネルを保持する。 |
| `batch_alarm_topic_arn` | 空なら通常の監視にも食品用 SNS を使う。両方未構成なら通常のアラームとログフィルターは作成せず、定期実行は不可。 |
| `bootstrap_ecs_services`、`image_tag` | 有効化には初期構築完了と配布済みの Batch タグが必要。 |

式は JST の `cron(分 時 日 月 曜日 年)`。分の間隔、日・月の数値、月末 L、曜日名や曜日名の範囲など[入力検査](01_applications/modules/batch_scheduler.tf)の範囲を使用し、日・曜日の片方は `?` とする。任意のジョブ名・コマンド・機密情報を変数で渡さない。[通常の起動ロール](01_applications/modules/batch_scheduler_iam.tf)は自アカウントの専用グループだけを信頼し、対象クラスターの指定リビジョンの実行、実行・タスクロールの ECS Tasks への委譲、専用 DLQ への送信に限定する。

### dev の反映後に確認する項目

以下は別途承認を得て dev だけで行う。異常系の試験は隔離した検証用の宛先と合成データを使い、共有 IAM や本来の配布先は変更しない。

1. dev ルートで `terraform output -json batch_schedules` を確認する。識別子ごとに `name`、`arn`、`enabled`、`schedule_expression`、`timezone`、`task_definition_arn` を控え、Scheduler の詳細で OFF、リビジョン、ロール、サブネット、公開 IP と SG を照合する。通常タスクは手動と同じ `shared_db_client`、`internal_app_client`、`batch_client` の3個。食品専用タスクは `terraform output -json nutrition_import` の `network_configuration` を使う。
2. 依存先を用意して1件だけ有効にし、次の予定時刻に Scheduler の `InvocationAttemptCount`、ECS のタスク ARN・リビジョン、置換後のジョブ名・予定時刻を照合する。処理後に STOPPED、コンテナの終了値0、ログ・DB の COMPLETED、対象ファイルを確認する。日次は同一タスクに親と各子の実行 ID が残り、全子で `d` が一致する。高頻度の成功 Slack がないことも確認する。
3. 同一の予定時刻で配送 ID だけを変えた再配送では完了済みの実行が増えず、実行中の手動投入では後発だけが非0になることを確認する。対象を無効化し、次の予定時刻を過ぎても配信されず、実行中のタスクは完了し、[手動実行](#ha-batch起動)が可能なことを確認する。
4. 検証用ターゲットの RunTask 拒否で再試行後の DLQ、検証用の取得不能イメージで開始前停止、異常入力で非0終了、遅延条件で時間超過を確認する。下記のアラームから Slack まで追跡する。試験後は元の状態に戻し、意図した受付だけが有効であることを再確認する。

### 配送と実行を切り分ける

`terraform output -json batch_monitoring` で通常用の `dlq_url`、`log_group`、`rule`、`topic_arn` を確認する。食品用の配送・停止は `nutrition_import` の出力と[食品の障害対応](../../ha-docs/food-import.md#障害時の判断)を使う。CloudWatch から SNS、Amazon Q、Slack へはアラーム遷移を通知する。継続中の同種障害はまとめられる。アラームだけで個々のタスクを特定できない場合は、次の順で調べる。

- **配送**　[再試行](01_applications/modules/batch_scheduler.tf)は最大2回、死活確認240秒、SQS 取込840秒、ほかは3,600秒まで。通常は DLQ の可視件数または [DLQ 送信失敗](https://docs.aws.amazon.com/scheduler/latest/UserGuide/monitoring-cloudwatch.html)で通知。両 DLQ は保持14日。下記で件数を確認し、必要時だけ属性を取得する。本文や受信ハンドルを記録しない。受信は一時的に不可視化し、メッセージは削除しない。
- **起動・実行**　[停止ルール](01_applications/modules/batch_scheduler_monitoring.tf)の `MatchedEvents` から同時刻のクラスターとファミリーを確認する。`stopCode`、停止理由、コンテナの終了値を調べる。値がなければ ECR、Parameter Store、実行ロール、接続、非0ならメモリ不足・Boot 起動・ジョブ異常を確認する。配送の再試行は実行中の障害には適用されない。
- **時間超過**　同期起動から死活確認4分、SQS 取込14分、その他60分で `BATCH_RUNTIME_EXCEEDED` を1回記録する。`RuntimeExceeded` は通常・食品とも通常系の通知先に送る。自動中断はしない。プロセス開始前やロック取得前はこの監視の対象外のため、長く PENDING のタスク、ログ未着、実行履歴の欠落も点検する。

```bash
DLQ_URL=$(terraform output -json batch_monitoring | jq -r .dlq_url)
aws sqs get-queue-attributes --queue-url "$DLQ_URL" --attribute-names ApproximateNumberOfMessages ApproximateNumberOfMessagesNotVisible
aws sqs receive-message --queue-url "$DLQ_URL" --max-number-of-messages 1 --visibility-timeout 30 --message-attribute-names ERROR_CODE RETRY_ATTEMPTS SCHEDULE_ARN --query 'Messages[].MessageAttributes'
aws ecs describe-tasks --cluster "$CLUSTER" --tasks "$TASK_ARN" --query 'tasks[].{task:taskArn,status:lastStatus,stop:stopCode,exit:containers[].exitCode}'
```

`CLUSTER` と `TASK_ARN` は対象の ECS から取得する。ログストリーム末尾のタスク ID を照合する。通常は `ha-batch/BatchContainer/タスクID`（1日）、食品用は `import` または `export` から始まる（30日）。環境・ジョブ名・予定時刻・起動 ID・対象期間と、実行 ID を突き合わせる。個人情報・例外本文・タスク入力全体を外部に転載しない。DB は参照権限で、確認した実行 ID をバインドして照合する。

```sql
SELECT i.JOB_NAME, e.JOB_EXECUTION_ID, e.STATUS, e.EXIT_CODE,
       p.PARAMETER_NAME, p.PARAMETER_VALUE, p.IDENTIFYING
FROM BATCH_JOB_EXECUTION e JOIN BATCH_JOB_INSTANCE i USING (JOB_INSTANCE_ID)
JOIN BATCH_JOB_EXECUTION_PARAMS p USING (JOB_EXECUTION_ID)
WHERE e.JOB_EXECUTION_ID = ?
  AND p.PARAMETER_NAME IN ('scheduledTime', 'run.id', 'd', 'm');
```

### 再実行の判断

受付を止め、配送中・実行中の処理がなくなってから実施する。起動の有無が不明な間は再投入しない。DB の実行中状態が残った場合はタスクと DB セッションの終了、未確定取引を担当者と確認する。履歴を直接書き換えない。完了済みなら重ねて起動せず、未実行・失敗なら原因を直し、元の予定日から求めた `d` または `m` と新しい `run.id` で起動する。DLQ の一括再投入は行わない。

日次は同日キーと Slack の送信結果を突き合わせ、失敗した子と未実行の子を順に実行する。月次は同じキーへの再配置で分析も再起動し得る。S3 配置後の通知・削除だけの失敗なら送信済みの成果物を再作成する必要性を判断する。健康情報連携は送信先、SQS 取込は受信・登録・削除結果を確認する。パージは復旧時点の削除条件と対象を再確認し、明示承認を得る。

## AI 健康分析の監視と復旧

[有効化と設定例](README.md#dev-の-ai-健康分析) ・ [監視定義](01_applications/modules/ai_health_monitoring.tf) ・ [料金試算](../../ha-docs/content/04_plans/1350/plan.md#料金試算)

### 配送から精算までの確認

1. 週次と月次は [共通の Scheduler](01_applications/modules/batch_scheduler.tf) から `BatchContainer` に `--spring.batch.job.name=aiHealthAnalysisBatchJob`、`analysisType=WEEKLY` または `analysisType=MONTHLY`、`run.id=scheduled`、`scheduledTime=<aws.scheduler.scheduled-time>` を渡す。予定時刻の置換と日本日付を確認する。配送は最長1時間、再試行2回。未達と DLQ 自体の失敗は[通常バッチの監視](#配送と実行を切り分ける)で調べる。
2. RunTask の受付後にタスク ARN、起動リビジョン、STOPPED の終了値と [Spring Batch の集計](../../ha-docs/content/03_design/03_batch/設計書_3.14.週間・月間AI健康分析バッチ.md#終了状態と通知)を照合する。起動失敗、強制停止、部分失敗・未確定を含む非0終了は共通の停止イベントと SNS で検知する。終了値0でも `AI_HEALTH_ANALYSIS` の `status=LIMIT` は残件確認が必要。成功・失敗・スキップ・未確定を確認する。60分超過は既存の警告を使う。予定した起動・終了の欠落や DLQ にない RunTask の失敗は運用側でも照合する。
3. [AWS/Bedrock の標準メトリクス](https://docs.aws.amazon.com/bedrock/latest/userguide/monitoring-runtime-metrics.html)は東京、選択した `ModelId`、5分単位。ClientErrors・ServerErrors・Throttles（各 `Invocation` 接頭辞）の合計が各1件以上、または `InvocationLatency` の最大値が1試行上限以上なら運用 SNS に通知する。モデル判定前のエラーはディメンションなしの系列とアプリログも調べる。実機でプロファイルの系列名、SNS ポリシーと KMS、通知先までの到達を確認する。
4. 5分の概算は `(InputTokenCount × 入力単価 + OutputTokenCount × 出力単価) / 1000000 + Invocations × 追加額上限`。月予算の `cost_alarm_percent`（既定10%）以上で通知する。受理数と分析成功数は別に確認する。他用途の同一モデル分も含み、料金改定前後・使用量不明・欠測で誤差が出る。予算到達や異常増加時は受付を止め、[予約・精算と保留](../../ha-docs/content/03_design/00_共通仕様/AI健康分析の同意と利用制限.md#精算と照合)を照合する。
5. [AWS Budgets](https://docs.aws.amazon.com/cost-management/latest/userguide/budgets-best-practices.html) の月次 COST は `Service = Amazon Bedrock` の請求範囲全体で、実績80%・100%超、予測100%超を既定の通知条件とする。予測には約5週間の履歴が必要で、請求更新にも遅延がある。費目・請求期間とアプリの JST 月次枠との差を確認する。未送信時の即時停止はアプリの予約処理が担う。確認記録に本人 ID、健康情報、入力・回答本文、認証情報を含めない。

### 停止と再作成

停止後の本人照会は保存時のモードに依存する。実通信を停止した dev では `common-dev.yml` の `stubflag=false` で実通信の履歴を照会できる。dev のスタブ構成から `ai_health.enabled=false` に戻すと `SPRING_APPLICATION_JSON` の上書きが外れ、既定の実通信履歴に切り替わる。サンプルが表示されなくても削除済みとは判定しない。本人による利用停止と環境全体の生成停止は別に確認する。

- **停止**　両方の `batch_schedules` を無効にし、配送待ち、実行中タスクと未精算分を確認する。ALB 停止や希望数0でも定期起動は残る。手動を含めて止める場合は `ai_health.enabled = false` も設定する。デプロイ後、旧タスクの終了と推論権限の撤去、受付停止後の呼出しがないことを確認する。請求照合中は予算通知を維持する。
- **復旧**　設定やタグを戻す場合は両入口の単価・版と月次枠を合わせる。起動済みか不明なら再送しない。失敗時は [業務 DB の状態](../../ha-docs/content/03_design/03_batch/設計書_3.14.週間・月間AI健康分析バッチ.md#再実行と障害復旧)を照合し、当初の日本時間の前日を `d`、区分を `analysisType` として新しい `run.id` で手動起動する。未確定の試行を再生成しない。
- **削除前**　dev の RDS は最終スナップショットを省略する。当月の消費額と未精算分を照合し、承認された方法で必要な台帳を保護する。証明書、共有データ、KMS や分析基盤の保持条件がある間は全体削除を避ける。全体削除は明示承認を得た使い捨て環境だけで行う。
- **削除後**　両スケジュール、共通グループ、実行中タスク、推論ポリシー、アラームと管理対象予算の残存を確認する。既存 SNS と外部予算の管理元は変更しない。過去の課金は残る。予算の削除後も当月の請求を追跡する。
- **再作成**　停止設定で開始する。既存の同名 IAM、Scheduler、予算と State の対応を照合し、重複時は作成を止める。過去の精算済み額・保留額を復元してから月次枠を有効にする。照合できなければ実通信は停止を維持する。同意を復元できなければ本人の再同意と定期設定が必要。

### 追加費用の目安

2026年12月31日確認。東京の USD、税・無料枠適用前。週4回・月1回を仮定し、停止時はこの2予定によるタスク起動と推論の費用は発生しない。

| 項目 | 概算 |
| --- | --- |
| [Fargate](https://aws.amazon.com/fargate/pricing/) と [公開 IPv4](https://aws.amazon.com/vpc/pricing/) | [東京の CPU・メモリ単価](https://pricing.us-east-1.amazonaws.com/offers/v1.0/aws/AmazonECS/20261210175500/ap-northeast-1/index.json)で `5 × 秒数 / 3600 × (0.25 × 0.05056 + 0.5 × 0.00553 + 0.005)`。1回60秒なら月0.00170、10分なら0.0170。実際はイメージ取得時間や1人ごとの処理時間に応じて増える |
| [Scheduler](https://aws.amazon.com/eventbridge/pricing/) | 通常5回分。月1,400万回の無料枠の残りと再配送分を確認 |
| [CloudWatch](https://aws.amazon.com/cloudwatch/pricing/) | 実通信中は標準4アラームと数式1アラームの計7メトリクスを [東京の月額単価](https://pricing.us-east-1.amazonaws.com/offers/v1.0/aws/AmazonCloudWatch/20261217171758/ap-northeast-1/index.json) 0.10 で概算し月0.70。共通監視を初めて構成する場合は既存4アラームと時間超過のカスタムメトリクスも別途発生。週月を止めても手動の実通信中は監視を維持 |
| [AWS Budgets](https://aws.amazon.com/aws-cost-management/aws-budgets/pricing/) | 監視・通知のみ。予算アクションは作成しない |
| その他 | 通信、ログ取込・保持、SNS、SQS、既存 KMS 等は利用量と既存契約による。新規 NAT、専用 Endpoint、常駐タスク、モデル呼び出しログの費用は加えていない |

実際の推論料金は [東京の単価と手動・定期別の試算](../../ha-docs/content/04_plans/1350/plan.md#手動と定期の併用)を参照する。

## RDS MySQL の新規作成と既存 DB の扱い

再作成する dev は MySQL `9.7.4` が既定。[Compose のタグ](../../ha-tools/docker/docker-compose.yml) は Community 版の指定。RDS の入力にはエンジン版を使用し、対応するパッチ 9.7.4.R3 の適用状況は対象 DB で別途確認する。東京リージョンでのエンジンとインスタンスクラスの提供状況を確認し、[DB 初期設定](README.md#6-1-dbへ接続しdbとアプリ用ユーザを作成するrds-の再作成ごと)を行う。旧 DB からの移行は不要。

以下の更新手順は、既存 DB を保持して使う場合に限る。

既存RDSの8.4系から9.7系への更新はメジャーアップグレードとなる。新規作成と異なり、バージョンを書き換えるだけでは実行できない。事前にスナップショットまたはBlue/Green環境で復元・移行を検証し、アプリとFlywayの実行を確認してから `db_allow_major_version_upgrade = true` を明示して適用する。既定値は `false`。この構成は `apply_immediately = true` のため、既存DBへの適用時には更新と接続断が発生し得る。

RDSの更新経路は8.4→9.7。8.0以前は順番に更新する。RDSの事前チェックでは、`mysql_native_password` のアカウント、削除された関数や予約語、証明書の期限切れなどが更新を妨げる場合がある。既存アカウントの認証方式は `caching_sha2_password` を使用し、実DBの `PrePatchCompatibility.log` と更新先バージョン・インスタンスクラスの提供状況を確認する。カスタムDB parameter groupを使用する場合は `mysql9.7` familyが必要。この構成ではカスタムgroupを指定していない。

[RDS MySQL のメジャーアップグレード](https://docs.aws.amazon.com/AmazonRDS/latest/UserGuide/USER_UpgradeDBInstance.MySQL.Major.html)は接続確認とは別作業。下記の検証にエンジン更新、DB 置換、認証方式の変更は不要。

## RDS の接続元と TLS 確認

**確認済みの範囲はリポジトリの定義とモックまで。実 DB の設定、稼働中のクライアント、各セッションの暗号化は未確認。** [RDS 定義](01_applications/modules/rds.tf)は `storage_encrypted = true`、`publicly_accessible = false`、DB 専用プライベートサブネット。保存時の暗号化と通信時の TLS は別に判定する。[受信規則](01_applications/modules/security_groups.tf)は `db` への TCP 3306 を `shared_db_client` と、有効時だけ [踏み台](01_applications/modules/ec2.tf)の `bastion` に許可する。

### クライアント別の確認結果

[ECS](01_applications/modules/ecs.tf) の Java 4 タスクは [共通の接続先](01_applications/modules/locals.tf)を `SPRING_DATASOURCE_URL` に設定する。RDS の `address:port` と DB 名に `?sslMode=REQUIRED&serverTimezone=Asia/Tokyo` を付ける。ユーザーは `db_app_username`、パスワードはタスク実行時に Parameter Store から注入する。以下の各行を個別に確認する。

| クライアント | dev の接続経路・設定根拠 | 実機で確認する接続 |
| --- | --- | --- |
| Dashboard | [共通 DataSource](../../ha-common/src/main/resources/common.yml)・MyBatis、Connector/J の TLS 必須 | 起動後の画面処理が借りた接続 |
| 一般 API | 同じ JDBC 設定、Flyway 無効 | 登録・照会処理の接続。liveness は証拠にならない |
| 管理 API | 同じ JDBC 設定、Flyway 無効 | 認証後の参照処理の接続 |
| Batch | 同じ JDBC 設定、Flyway 無効。[ジョブ管理](../../ha-batch/src/main/resources/application.yml)は JDBC、[業務処理](../../ha-db/README.md#mybatis)は MyBatis | 単発タスク内のジョブ管理と業務処理で使用する接続 |
| 起動時 Flyway | Dashboard だけ `SPRING_FLYWAY_ENABLED=true`、`classpath:/db/migration`。専用 URL・ユーザー・DataSource の上書きがなく、[Spring Boot](https://docs.spring.io/spring-boot/how-to/data-initialization.html) がアプリと同じ DataSource を使用 | 起動中の Flyway 自身の接続。起動後のプールの結果だけでは未確認 |
| 手動 Flyway Maven | [ha-db のプラグイン](../../ha-db/pom.xml)は実行元の `SPRING_DATASOURCE_URL` 等を使用。[手順](../../ha-tools/docker/README.md#flywayの手動実行)は local 用。dev の定常経路にはない | RDS で使う場合のみ、実効 URL に `sslMode=REQUIRED` 以上を明示しプラグインのセッションを確認 |
| MySQL CLI | [README](README.md#6-1-dbへ接続しdbとアプリ用ユーザを作成するrds-の再作成ごと)・[QUICKSTART](QUICKSTART.md) は SSM 経由で `127.0.0.1:13306`。[出力](01_applications/modules/outputs.tf)の `db_connect_command`・`db_create_database_command` は到達可能なホストから RDS 名に直結。いずれも `--ssl-mode=REQUIRED` | マスターとアプリ用ユーザー、利用経路ごとに確認。確認目的で作成 SQL は流さない |
| Python・その他 | Track の [Django](../../ha_track/ha_track/settings.py) は既定 SQLite、[連携先](../../ha_track/api/util/dynamo_util.py)は DynamoDB。計算 Lambda と [DB 資料生成](../../ha-tools/db/)にも RDS 接続なし | 対象外。管理外の GUI・スクリプト・CI は利用者が棚卸しし、存在すれば個別に TLS を必須化して確認 |

[local Compose](../../ha-tools/docker/docker-compose.yml) は `mysql:3306`、`useSSL=false`、4 アプリで Flyway 有効。これらの設定やローカル DB テストの結果を dev に流用しない。

### 実機での判定

1. 承認済み環境で RDS の暗号化が有効、パブリックアクセスが無効、サブネットと全 SG の実効規則が上記どおりか照合する。[RDS MySQL 9.7](https://docs.aws.amazon.com/AmazonRDS/latest/UserGuide/mysql-ssl-connections.require-ssl.html) の `require_secure_transport` は既定で ON。対象 DB でも下記の値が 1 であることを確認する。
2. CLI ではログイン直後、JDBC では検証用の処理で実際に借りた同一の `Connection` を返却する前に、次を実行する。Flyway は検証専用のコールバックでその接続を使うか、実行中に下記のサーバー側確認を行う。確認のためにマイグレーションを追加・再適用しない。

```sql
SELECT CONNECTION_ID(), @@GLOBAL.require_secure_transport;
SHOW SESSION STATUS LIKE 'Ssl_version';
SHOW SESSION STATUS LIKE 'Ssl_cipher';
```

3. 他の接続を観測する場合は、権限のある運用者が [Performance Schema](https://dev.mysql.com/doc/refman/9.7/en/performance-schema-status-variable-tables.html) で照合する。下記の `?` に対象の接続 ID をバインドする。CLI なら数値に置換する。プールの複数接続、再接続、短命の Batch・Flyway を区別する。同じ DB ユーザー名や観測側のセッションだけで帰属を判断しない。

```sql
SELECT t.PROCESSLIST_ID, s.VARIABLE_NAME, s.VARIABLE_VALUE
FROM performance_schema.threads AS t
JOIN performance_schema.status_by_thread AS s ON s.THREAD_ID = t.THREAD_ID
WHERE t.PROCESSLIST_ID = ?
  AND s.VARIABLE_NAME IN ('Ssl_version', 'Ssl_cipher');
```

4. 記録するのは実施日時、クライアント・処理、接続 ID、TLS 版、暗号スイート、判定。各接続で TLS 版と [暗号スイート](https://dev.mysql.com/doc/refman/9.7/en/using-encrypted-connections.html) がともに空でないこと。空なら利用を止めて設定を確認する。権限不足、終了済み、識別不能、行欠落は未確認として再測定する。別の CLI の成功や保存時暗号化だけでは合格にしない。

### 接続先の身元検証への移行案

[Connector/J の `REQUIRED`](https://dev.mysql.com/doc/connector-j/en/connector-j-connp-props-security.html) は平文へのフォールバックを防ぐ。信頼する CA と接続先名の一致は未検証で、接続先のなりすましリスクが残る。次は後続作業とする。

1. RDS の CA 識別子と有効期限を棚卸しし、[AWS 配布のリージョン別またはグローバルバンドル](https://docs.aws.amazon.com/AmazonRDS/latest/UserGuide/UsingWithRDS.SSL.html)から必要なルート CA だけを専用の信頼ストアに登録する。中間・サーバー証明書は固定しない。更新時は新旧ルートを重複配布し、全クライアントの再接続を確認後に旧ルートを外す。
2. Java 4 タスクと手動 Flyway の実行環境に信頼ストアを配布し、Connector/J の `trustCertificateKeyStoreUrl` と形式を指定する。資格情報は URL に書かない。RDS の実エンドポイント名で `sslMode=VERIFY_IDENTITY` を検証する。起動時 Flyway も含める。
3. [MySQL CLI](https://docs.aws.amazon.com/AmazonRDS/latest/UserGuide/USER_ConnectToInstanceSSL.CLI.html) は `--ssl-ca` と `--ssl-mode=VERIFY_IDENTITY` を使う。SSM 転送の `127.0.0.1` は証明書の名前と一致しない。隔離したクライアント内でのみ実エンドポイント名をループバックに解決して転送ポートに接続するか、VPC 内で実名に直結する。転送先には RDS の実名を維持する。
4. 検証環境で正しい CA・名前で接続でき、未信頼 CA または名前不一致で失敗することを確認して段階的に切り替える。失敗時は切替を止め、信頼ストア・接続名・時刻を確認する。平文接続は許可しない。
