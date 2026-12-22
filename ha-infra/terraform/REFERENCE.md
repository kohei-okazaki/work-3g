# Terraform構成・設定の補足

反映手順は [README](README.md) を参照。

## 管理画面の生成物と CloudFront Function の検証

Node.js 24 と管理画面の依存パッケージを準備し、リポジトリルートで実行する。[配信設定テスト](01_applications/modules/tests/root_front.tftest.hcl)が生成したローカルモックの Function と S3 ポリシーを[生成物テスト](01_applications/modules/tests/root_front_routes.mjs)に渡す。外部から取得した JSON や実 State は使わない。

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
`ha-batch` のS3権限は `analysis/` と `monthly/healthinfo/` へのアップロードだけとし、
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

## ha-batch起動

`ha-batch` は常駐サービスではなく、ECS Fargateの単発タスクとして起動する。
基本コマンドは次で確認できる。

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

## RDS MySQL の新規作成と既存 DB の扱い

再作成する dev は MySQL `9.7.4` が既定。東京リージョンでのエンジンとインスタンスクラスの提供状況を確認し、[DB 初期設定](README.md#6-1-dbへ接続しdbとアプリ用ユーザを作成するrds-の再作成ごと)を行う。旧 DB からの移行は不要。

以下の更新手順は、既存 DB を保持して使う場合に限る。

既存RDSの8.4系から9.7系への更新はメジャーアップグレードとなる。新規作成と異なり、バージョンを書き換えるだけでは実行できない。事前にスナップショットまたはBlue/Green環境で復元・移行を検証し、アプリとFlywayの実行を確認してから `db_allow_major_version_upgrade = true` を明示して適用する。既定値は `false`。この構成は `apply_immediately = true` のため、既存DBへの適用時には更新と接続断が発生し得る。

RDSの更新経路は8.4→9.7。8.0以前は順番に更新する。RDSの事前チェックでは、`mysql_native_password` のアカウント、削除された関数や予約語、証明書の期限切れなどが更新を妨げる場合がある。既存アカウントの認証方式は `caching_sha2_password` を使用し、実DBの `PrePatchCompatibility.log` と更新先バージョン・インスタンスクラスの提供状況を確認する。カスタムDB parameter groupを使用する場合は `mysql9.7` familyが必要。この構成ではカスタムgroupを指定していない。

RDS 9.7ではTLS接続が既定で必須となるため、ECSへ渡す `SPRING_DATASOURCE_URL` は `sslMode=REQUIRED` を使用する。外部のDBクライアントやFlyway MavenコマンドからRDSへ接続するときも、TLS対応のURLを指定する。`REQUIRED` は暗号化を必須にするが、CAとホスト名の検証は行わない。サーバ証明書を検証する構成ではRDS CAをJava trust storeへ登録し、`sslMode=VERIFY_IDENTITY` と実際のRDSエンドポイントを使用する。

公式資料: [RDS MySQLのメジャーアップグレード](https://docs.aws.amazon.com/AmazonRDS/latest/UserGuide/USER_UpgradeDBInstance.MySQL.Major.html)、[RDSのTLS接続要件](https://docs.aws.amazon.com/AmazonRDS/latest/UserGuide/mysql-ssl-connections.require-ssl.html)、[Connector/JのSSL設定](https://dev.mysql.com/doc/connector-j/en/connector-j-connp-props-security.html)。
