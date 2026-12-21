# 健康管理アプリのAWS反映手順（CloudShell・CodePipeline）

東京リージョン（`ap-northeast-1`）で作業する。TerraformとDBの初期設定にはCloudShellを使い、アプリのビルドと反映には作成済みのCodePipelineを使う。

ローカルのDocker Composeではアプリが `local` 設定で起動し、ブラウザから `http://localhost:8080`（dashboard）や `http://localhost:8083`（rootフロント）へ接続する。AWS devの公開URLはHTTPSとし、ECSの公開サービスはALBの443番、rootフロントはCloudFrontで公開する。ALBからECSタスクへの転送とVPC内のAPI間通信はHTTPを使う。

| 基盤 | Terraformの配置 | 管理対象 |
| --- | --- | --- |
| アプリ基盤 | `01_applications/environments/dev` | VPC、ECS、ECR、EC2、RDS、DynamoDB、共用S3、アプリ用IAM・ログ・SQS、公開用ALB、フロント配信用CloudFrontと非公開S3 |
| データ分析基盤 | `02_analytics/environments/dev` | EventBridge、Step Functions、Glue、Athena、SNS、Amazon Q、分析用IAM・ログ・DLQ |

IAMはそれぞれの `modules/iam.tf` に定義する。共用リソースはアプリ基盤で管理し、バケット名などを分析側へ渡す。
リソースや分析処理、RDSアップグレードの詳細は [構成・設定の補足](REFERENCE.md) を参照。

## 事前準備（初回のみ）

- state用S3バケット `healthinfo-tfstate` を東京リージョンに用意する。バージョニング有効、SSE-S3暗号化、パブリックアクセスはすべてブロックする。バージョニングを初めて有効にした場合は15分待つ。
- CloudShell利用者に、Terraformでのリソース操作とSSM接続の権限を付与する。stateアクセス権限の例は [こちら](state-backend-policy.example.json)。
- CodePipelineの利用者にパイプラインの実行・結果確認とECRのイメージ参照を許可する。ECRへのpushはCodeBuildのサービスロールに許可する。
- 両基盤の `environments/dev/terraform.tfvars` を用意する。未作成なら各 `terraform.tfvars.example` をコピーする。
- アプリ側は4つの `*_desired_count` を初回の `apply` では `0` にする。別途ホストするフロントから公開root APIを呼び出す場合は `root_front_url` にそのHTTPSオリジンを設定する。CloudFrontで公開する場合は手順3で設定する。分析側は実際の `slack_team_id` / `slack_channel_id` を指定し、Amazon QとSlack workspaceの認可・チャンネルへの招待を済ませる。
- Systems ManagerのParameter Storeに以下を登録する。名前は既定の `project_name=healthinfo-app`、`app_env=dev` の例。既にある場合は再作成不要。

| パラメータ名 | 種類・用途 |
| --- | --- |
| `/healthinfo-app-dev/db/master/password` | SecureString：RDSマスターパスワード。tfvarsの `db_master_password_parameter_version` と登録バージョンを合わせる |
| `/healthinfo-app-dev/db/app/password` | SecureString：アプリ用DBユーザのパスワード |
| `/healthinfo-app-dev/ha-track/django-secret-key` | SecureString：Djangoの秘密鍵 |
| `/healthinfo-app-dev/ha-track/signing-key` | SecureString。Batch と Track の署名専用に環境ごとに生成した32バイト以上の乱数を16進表記で登録。両タスクの起動前に用意し、更新時は両者を新しい鍵で起動する。 |
| `/dev/root_jwt_secret` | SecureString：JWT署名用の値 |
| `/dev/crypt_key`、`/dev/crypt_mode`、`/dev/crypt_shift`、`/dev/slack_token`、`/dev/system_mailaddress` | String：各アプリ設定値 |

stateは同じバケット内で分け、S3のロックファイルを使用する。設定済みの `backend.hcl` をそのまま使用する。

| 基盤 | stateの保存先 |
| --- | --- |
| アプリ基盤 | `s3://healthinfo-tfstate/dev/application/terraform.tfstate` |
| データ分析基盤 | `s3://healthinfo-tfstate/dev/analytics/terraform.tfstate` |

## HTTPS送信先の設定

既存環境でも、反映前にアプリ基盤の `environments/dev/terraform.tfvars` に `https_egress_cidrs` を追加する。[変数例](01_applications/environments/dev/terraform.tfvars.example)のコメントには文書用アドレスを使っているため、環境で許可した**接続先**のIPv4 CIDRに置き換える。未設定のまま反映しない。

| 項目 | TCP 443の送信元 | 許可する宛先の確認項目 |
| --- | --- | --- |
| `ecs` | 全ECSタスク（Track、Batchを含む） | ECR API・レジストリ、CloudWatch Logs、Parameter Storeなど、[タスクの起動・実行に必要なサービス](https://docs.aws.amazon.com/AmazonECS/latest/developerguide/fargate-task-networking.html) |
| `java` | Dashboard、API、管理API、Batch | `ecs` に含まれないSQS、SES、計算API、SlackのAPI・ファイル送信先など。追加分がないときは `[]` |
| `bastion` | 踏み台EC2 | [Systems Managerの接続先](https://docs.aws.amazon.com/systems-manager/latest/userguide/setup-create-vpc.html)（SSM、SSM Messages、利用構成に応じてEC2 Messages） |

`ecs` と `bastion` は各1件以上指定する。各値はネットワークアドレス形式の `/8` 〜 `/32` に限り、必要な最小範囲を選ぶ。リージョン内のS3とTrack用DynamoDBは[AWS管理プレフィックスリスト](https://docs.aws.amazon.com/vpc/latest/userguide/working-with-aws-managed-prefix-lists.html)をTerraformから参照するため、CIDRの入力は不要。Terraformの実行者には `ec2:DescribePrefixLists` の権限が必要。

セキュリティグループはIPアドレスで制限する。接続先のDNS応答が変わる場合は、サービス側の変更に合わせて許可範囲を更新する。送信先が確定できない場合は、安定した接続先を用意するまで反映を保留する。反映前に送信ルールの差分とルール数の上限を確認し、反映後はECSの新規タスク起動、内部API・DB・外部サービス接続、踏み台のSSM接続とパッケージ取得を確認する。

## 反映前のチェック

毎回、ZIPを作る前に、反映するコミットをローカルのリポジトリルートで検査する。LinuxのBash（WindowsではWSL2）で、Terraform `1.17.3`、[TFLint](https://github.com/terraform-linters/tflint/releases/tag/v0.66.0)（動作確認版 `0.66.0`）、Python 3.11以上を用意する。AWSへのログインは不要。両基盤とも検査には `.tf` を一時コピーし、手元の `tfvars`・state・ロックファイルは使わない。

### TerraformとTFLint

```bash
tflint --version
bash ha-tools/scripts/verification/terraform.sh --verbose --all
```

[検証スクリプト](../../ha-tools/scripts/verification/terraform.sh)は基盤ごとに `fmt -check -recursive`、`init -backend=false`、`validate`、`tflint` の順に実行する。初期化にはAWS Provider `6.75.0` の取得が必要。

TFLintは[共通設定](.tflint.hcl)の内蔵推奨ルールで `environments/dev` と `modules` をそれぞれ検査する。`01_applications`、`01_applications-modules`、`02_analytics`、`02_analytics-modules` の4件すべてで `PASS` を確認する。

### TrivyによるIaC検査

Trivyがない場合は、Linux x86_64で次のコマンドを実行する。固定版のハッシュを検証し、現在のシェルで使えるようにする。

```bash
scanner=$(bash ha-tools/scripts/verification/install-trivy.sh) && export PATH="$scanner:$PATH"
```

同じシェルで検査を実行する。

```bash
trivy --version
python3 ha-tools/scripts/verification/security.py iac
```

[検査スクリプト](../../ha-tools/scripts/verification/security.py)は `trivy config` で両基盤と計算APIのCloudFormationを検査する。`target/security/` の `01_applications`、`02_analytics`、`cloudformation` ごとにJSONで指摘箇所を、XMLで判定を確認する。依存ライブラリ・Dockerイメージの検査は[共通の脆弱性検査手順](../../ha-docs/verification.md#脆弱性検査)を参照する。

**両方の検証が成功してから手順1へ進む。** TFLintの指摘、検査エラーや未実行があれば反映を止め、原因を解消して再検査する。IaC検査の終了コードは `1` がCritical・High・重要度不明の検出、`2` が検査異常で、いずれも反映を止める。`0` でもMediumは影響と対応要否を確認し、Lowも記録する。

## 1. ZIPをアップロードして展開する

リポジトリの `ha-infra/terraform/` にある `01_applications`、`02_analytics` を**フォルダ名ごと**ZIPにし、CloudShellの「Actions」→「Upload file」で `/home/cloudshell-user` へ1つずつアップロードする。
設定済みの `terraform.tfvars`、`backend.hcl`、存在する場合は `.terraform.lock.hcl` も含める。ロックファイルのAWS Providerの版が `versions.tf` と一致することを確認する。`.terraform/`、state・バックアップ、planファイル、生成済みの `application.auto.tfvars.json` は除外する。

```bash
cd /home/cloudshell-user
unzip 01_applications.zip
unzip 02_analytics.zip
```

展開後、`/home/cloudshell-user/01_applications/environments/dev/main.tf` と分析側の同じ配置に `main.tf` があることを確認する。既に展開済みのフォルダがある場合は、必要な設定を保管して退避してから展開する。

## 2. CloudShellを準備する

新しいセッションでは、この節を再実行する。大きなファイルは `/tmp/work` に置く。stateはS3に残る。

```bash
export AWS_REGION=ap-northeast-1
export AWS_DEFAULT_REGION="$AWS_REGION"
export TF_WORKSPACE=default
export TF_PLUGIN_CACHE_DIR=/tmp/work/plugin-cache
APP_TF_DIR=/home/cloudshell-user/01_applications/environments/dev
ANALYTICS_TF_DIR=/home/cloudshell-user/02_analytics/environments/dev
mkdir -p "$TF_PLUGIN_CACHE_DIR"

sudo dnf install -y dnf-plugins-core shadow-utils
sudo dnf config-manager --add-repo https://rpm.releases.hashicorp.com/AmazonLinux/hashicorp.repo
sudo dnf install -y terraform-1.17.3
terraform version
aws sts get-caller-identity
docker info
```

Terraformは[HashiCorp公式のAmazon Linux向けリポジトリ](https://developer.hashicorp.com/terraform/install)から両基盤の `versions.tf` が指定する `1.17.3` をインストールする。
アプリと分析で `TF_DATA_DIR` を分ける。以下の各手順の `export` を省略しない。
長時間のapply中もCloudShellを操作し、無操作によるセッション終了を防ぐ。

## 3. アプリ基盤を反映する

外部に公開する場合は、アプリ基盤の `terraform.tfvars` に管理しているDNSドメインを設定する。`https_domain_name = "dev.example.com"` の場合、有効なサービスには `dashboard.dev.example.com`、`ha-api.dev.example.com`、`root-api.dev.example.com`、`track.dev.example.com` の対応する名前が付く。外部からの入口はALBのHTTPS 443番になる。`https_domain_name` が空の場合はALBを作成せず、ECSタスクへの外部からの直接HTTPも閉じる。VPC内のAPI間通信にはCloud Mapを使う。

- **Route 53を使う場合**は、公開ホストゾーンのIDを `https_route53_zone_id` に設定する。Terraformが公開対象のAlias Aレコードを管理し、`https_certificate_arn` が空ならACM証明書の申請とDNS検証も行う。[ACMのDNS検証](https://docs.aws.amazon.com/acm/latest/userguide/dns-validation.html) [Route 53のALB向けAlias](https://docs.aws.amazon.com/Route53/latest/DeveloperGuide/routing-to-elb-load-balancer.html)
- **外部DNSを使う場合**は、公開するホスト名をカバーするACM証明書を東京リージョンで発行済みにし、`https_certificate_arn` にそのARNを設定する。反映後、公開する各ホスト名のCNAMEを `terraform output -raw https_alb_dns_name` で取得したALBのDNS名へ向ける。
- `ha-api`、`root-api`、`track` の公開範囲は既存の `*_public_allowed_cidr` で指定する。空のサービスはALB経由で公開しない。`track` の既定値は空。すでに稼働中の `track` を公開する場合は、ここで反映する前に `/healthz` を含むイメージをECRへ登録しておく。

`ha-root-front` もHTTPSで公開する場合は `root_front_https_enabled = true` を設定する。`https_domain_name = "dev.example.com"` の例では、Terraformがフロント専用の非公開S3バケットとCloudFrontを作り、`https://root.dev.example.com` を `root_front_url` として出力する。root APIのCORSにもこのオリジンが設定される。フロントからAPIを呼べるよう、`root_api_public_allowed_cidr` には利用者のブラウザからの接続を許可するCIDRを指定する。

- CloudFrontをTerraformで管理する場合は、生成したHTTPSオリジンが `root_front_url` の入力値に優先する。フロントを使わない場合は `root_front_url` を省略する。別途ホストするフロントと公開root APIを組み合わせる場合は、古い `http://` の値をHTTPSオリジンに変更してから反映する。
- **Route 53を使う場合**は、TerraformがフロントのAliasレコードを管理する。`root_front_certificate_arn` が空なら、CloudFront用の証明書を **`us-east-1`** で発行し、DNSを検証する。
- **外部DNSを使う場合**は、フロントのホスト名をカバーする **`us-east-1`** の発行済み証明書を `root_front_certificate_arn` に指定する。反映後にフロントのCNAMEを `terraform output -raw root_front_cloudfront_domain_name` で取得したCloudFrontのDNS名へ向ける。[CloudFrontの証明書リージョン](https://docs.aws.amazon.com/AmazonCloudFront/latest/DeveloperGuide/cnames-and-https-requirements.html#https-requirements-aws-region)

```bash
export TF_DATA_DIR=/tmp/work/application
cd "$APP_TF_DIR"
terraform init -backend-config=backend.hcl
terraform validate
terraform plan
terraform apply
```

各コマンドが成功したことを確認してから次へ進む。`plan` の内容を確認して `apply` の確認に `yes` と入力する。

## 4. 共有情報を渡して、データ分析基盤を反映する

アプリ側の出力を分析側の変数ファイルへ書き出す。アプリ基盤を再構築した場合も、この受け渡しを再実行する。

```bash
export TF_DATA_DIR=/tmp/work/application
terraform -chdir="$APP_TF_DIR" output -json analytics_inputs > /tmp/work/application-inputs.json &&
  mv /tmp/work/application-inputs.json "$ANALYTICS_TF_DIR/application.auto.tfvars.json"
```

書き出し成功後、分析側を反映する。生成したJSONの値は `terraform.tfvars` の同じ項目より優先される。

```bash
export TF_DATA_DIR=/tmp/work/analytics
cd "$ANALYTICS_TF_DIR"
terraform init -backend-config=backend.hcl
terraform validate
terraform plan
terraform apply
```

月次CSVの出力は、分析基盤の反映が完了してから開始する。

## 5. CodePipelineでビルド・反映する

反映対象のコミットを、各パイプラインのソースに設定したブランチへpushする。コンテナのDockerfileはテストをスキップするため、テスト済みのソースを使用する。

### 5-1. コンテナイメージをECRへ登録する

各CodeBuildプロジェクトの `ECR_REPOSITORY_URI` が、手順3で作成したECRリポジトリのURLと一致することを確認する。CodeBuildは `:dev` タグで登録するため、アプリ側の `image_tag` は `dev` にする。

| 対象アプリ | `ECR_REPOSITORY_URI` に対応するTerraform出力 | ECSサービス名の出力 |
| --- | --- | --- |
| `ha-api` | `api_ecr_repository_url` | `api_service_name` |
| `ha-dashboard` | `dashboard_ecr_repository_url` | `dashboard_service_name` |
| `ha-batch` | `batch_ecr_repository_url` | — |
| `ha-root-api` | `root_api_ecr_repository_url` | `root_api_service_name` |
| `ha-track` | `track_ecr_repository_url` | `track_service_name` |

ECSのデプロイスクリプトをCodePipelineのCommandsアクションで実行する場合は、`AWS_DEFAULT_REGION=ap-northeast-1`、`ECS_CLUSTER_NAME` に `cluster_name` の出力、`ECS_SERVICE_NAME` に対象サービス名の出力を設定する。Terraform出力はアプリ基盤から確認する。以下は `ha-api` の例。

```bash
export TF_DATA_DIR=/tmp/work/application
terraform -chdir="$APP_TF_DIR" output api_ecr_repository_url
terraform -chdir="$APP_TF_DIR" output cluster_name
terraform -chdir="$APP_TF_DIR" output api_service_name
```

1. 東京リージョンのCodePipelineコンソールで、表の各アプリに対応するパイプラインを開く。対象コミットの実行が進行中なら完了を待つ。対象コミットのイメージが今回のECRに未登録なら、ソースの最新コミットが反映対象であることを確認し、「変更のリリース（Release change）」を選ぶ。ECRを再作成した場合は、対象コミットに過去の成功履歴があっても再実行する。
2. 実行履歴で対象コミットの実行が成功したことを確認する。続いてECRコンソールの5つのリポジトリで、今回のビルドのイメージに `dev` タグが付いていることを確認する。
3. 初回は4つのECSサービスの `desired_count` が `0` の状態で進め、イメージ登録後に手順6で起動する。リポジトリのデプロイスクリプトは再デプロイを要求し、サービスの `desired_count` はTerraformで設定する。

### 5-2. `ha-root-front` の静的サイトを公開する

1. フロント用CodeBuildの `API_BASE_URL` に、アプリ基盤で `terraform output -raw root_api_url` を実行して得た `https://` から始まるベースURLを設定する。出力に含まれる末尾の `/` もそのまま使う。
2. `root_front_https_enabled = true` の場合は、`ha-root-front` CodePipelineのS3デプロイアクションの `BucketName` に `terraform output -raw root_front_bucket_name` の値を設定し、`Extract = true` にする。`CannedACL` は未指定にする。パイプラインのサービスロールのポリシーも、デプロイ先バケットとそのオブジェクトを対象にする。ポリシー例のバケット名は実際の出力に合わせる。既存のフロントを更新する場合は、既存のS3デプロイ先と `root_front_url` を使用する。[サービスロールのポリシー例](../cd/code_pipeline用ポリシー/ha-root-front-cd-dev-policy.json) [CodePipelineのS3デプロイアクションと必要権限](https://docs.aws.amazon.com/codepipeline/latest/userguide/action-reference-S3Deploy.html)
3. `ha-root-front` のCodePipelineを実行し、対象コミットのビルドとS3へのデプロイが成功したことを確認する。CloudFrontを有効にした場合は、`terraform output -raw root_front_cloudfront_distribution_id` で配信IDを確認し、`terraform output -raw root_front_url` のHTTPS URLを開く。root APIとの接続は、タスクを起動する手順6-2の後に確認する。

## 6. アプリを起動・更新する

手順5-1で5つのECRイメージの登録を確認してから進む。
初回は「6-1」「6-2」の順に進める。DBとアプリ用ユーザを作成済みの場合は「6-1」を省略する。同じタグで手動再デプロイする場合は「6-3」を使用する。

まず、CloudShellのターミナル1でアプリ基盤の作業環境を設定する。

```bash
export AWS_REGION=ap-northeast-1
export AWS_DEFAULT_REGION="$AWS_REGION"
export TF_WORKSPACE=default
export TF_DATA_DIR=/tmp/work/application
export TF_PLUGIN_CACHE_DIR=/tmp/work/plugin-cache
APP_TF_DIR=/home/cloudshell-user/01_applications/environments/dev
mkdir -p "$TF_PLUGIN_CACHE_DIR"
cd "$APP_TF_DIR"
terraform init -backend-config=backend.hcl
```

### 6-1. DBへ接続し、DBとアプリ用ユーザを作成する（初回のみ）

RDSは非公開のため、**CloudShell → SSM → 踏み台EC2 → RDS** の順で接続する。
同じCloudShell環境でターミナルを2つ開く。

#### ターミナル1：接続用トンネルを開く

踏み台がSystems Managerの管理対象としてオンラインで、SSM Agentが `3.1.1374.0` 以上であることが前提。

```bash
if ! command -v session-manager-plugin >/dev/null; then
  case "$(uname -m)" in
    x86_64) PLUGIN_ARCH=linux_64bit ;;
    aarch64) PLUGIN_ARCH=linux_arm64 ;;
  esac
  sudo dnf install -y "https://s3.amazonaws.com/session-manager-downloads/plugin/latest/$PLUGIN_ARCH/session-manager-plugin.rpm"
fi
DB_HOST=$(terraform output -raw db_endpoint_address)
DB_PORT=$(terraform output -raw db_port)
BASTION_ID=$(terraform output -raw bastion_instance_id)

aws ssm start-session --target "$BASTION_ID" \
  --document-name AWS-StartPortForwardingSessionToRemoteHost \
  --parameters "{\"host\":[\"$DB_HOST\"],\"portNumber\":[\"$DB_PORT\"],\"localPortNumber\":[\"13306\"]}"
```

このターミナルは接続したままにする。

#### ターミナル2：MySQLに接続して初期設定する

以下は既定のマスターユーザ名 `healthapp_master` の例。変更している場合はtfvarsの値に合わせる。
パスワードには事前にParameter Storeへ登録したRDSマスターパスワードを入力する。

```bash
docker run --rm -it --network host mysql:9.7.4 \
  mysql --ssl-mode=REQUIRED -h 127.0.0.1 -P 13306 -u healthapp_master -p
```

MySQL内で以下を実行する。DB名・ユーザ名を変更している場合はtfvarsに合わせ、`<APP_DB_PASSWORD>` はParameter Storeのアプリ用パスワードへ置き換える。

```sql
CREATE DATABASE IF NOT EXISTS work3g;
CREATE USER 'app_user'@'%' IDENTIFIED WITH caching_sha2_password BY '<APP_DB_PASSWORD>';
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, DROP, INDEX, REFERENCES ON work3g.* TO 'app_user'@'%';
```

マスター接続を `exit` で終了し、アプリ用ユーザでも接続できることを確認する。

```bash
docker run --rm -it --network host mysql:9.7.4 \
  mysql --ssl-mode=REQUIRED -h 127.0.0.1 -P 13306 -u app_user -p work3g
```

確認後はMySQLで `exit`、ターミナル1で `Ctrl+C` を入力してトンネルを閉じる。
以降はターミナル1で作業する。

### 6-2. ECSサービスを起動する

`/home/cloudshell-user/01_applications/environments/dev/terraform.tfvars` の以下の値を変更する。

```hcl
dashboard_desired_count = 1
api_desired_count       = 1
root_api_desired_count  = 1
track_desired_count     = 1
```

変更を反映する。

```bash
cd "$APP_TF_DIR"
terraform validate
terraform plan
terraform apply
```

各コマンドの成功を確認してから次へ進む。`plan` の内容を確認し、`apply` の確認に `yes` と入力する。
`ha-dashboard` の起動時にFlywayがテーブルを作成・更新する。バッチは常駐させず、必要時に単発タスクとして実行する。

HTTPSを有効化した場合は、ALBのターゲットが `healthy` になったことを確認し、Terraform出力の `dashboard_url`、`api_url`、`root_api_url`、`track_url` のうち公開対象のURLで接続を確認する。既存環境では、反映時にタスクのパブリックIPへの直接HTTPが閉じるため、クライアントの接続先を新しいHTTPS URLに切り替える。`dashboard` のメールに記載されるURLは `dashboard_url` が既定となる。上書きする場合は `health_info_dashboard_url` にHTTPS URLを設定する。

フロントを配布した場合は `root_front_url` で画面を開き、画面URLへの直接アクセス、ログイン、root APIへの接続を確認する。旧フロントから切り替える場合は、この確認後に旧S3サイトの公開を終了する。

### 6-3. 同じイメージタグで手動再デプロイする場合

通常の更新は手順5で対象のCodePipelineを実行し、デプロイ結果を確認する。稼働中のECSサービスを手動で再デプロイする場合は、ECRへの登録後に以下を実行する。

```bash
export TF_DATA_DIR=/tmp/work/application
cd "$APP_TF_DIR"
CLUSTER=$(terraform output -raw cluster_name)
for app in dashboard api root_api track; do
  SERVICE=$(terraform output -raw "${app}_service_name") || break
  aws ecs update-service --cluster "$CLUSTER" --service "$SERVICE" \
    --force-new-deployment --query 'service.serviceName' --output text || break
done
```

## 削除する場合

分析基盤、アプリ基盤の順に削除する。データも削除対象になるため、必要なものを保管してから実行する。state専用バケットは削除されない。
Terraformで作成したフロント配信用S3バケットは、CodePipelineで再生成できる配布物とともに削除される。再作成後は手順5-2でフロントを再配布する。
新しいセッションの場合は手順2と、各基盤の `init` を先に実行する。

```bash
export TF_DATA_DIR=/tmp/work/analytics
terraform -chdir="$ANALYTICS_TF_DIR" destroy

export TF_DATA_DIR=/tmp/work/application
terraform -chdir="$APP_TF_DIR" destroy
```

参考：[CloudShellのZIP転送](https://docs.aws.amazon.com/cloudshell/latest/userguide/multiple-files-upload-download.html)、[CodePipelineの手動実行](https://docs.aws.amazon.com/ja_jp/codepipeline/latest/userguide/pipelines-rerun-manually.html)、[ECRのイメージ詳細](https://docs.aws.amazon.com/AmazonECR/latest/userguide/image-info.html)、[SSMのリモートホスト接続](https://docs.aws.amazon.com/systems-manager/latest/userguide/session-manager-working-with-sessions-start.html#sessions-remote-port-forwarding)。
