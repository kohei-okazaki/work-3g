# dev の構築・更新・削除

**HTTPS 移行は配布保留中。** [解消条件と事前準備](README.md#利用者の事前準備)を満たした場合に限り、利用者が各段階の差分を確認して実行する。

| 作業 | 実行順 |
| --- | --- |
| 新規作成・再作成 | 1 → 2 → 3 → 4（分析時のみ）→ 5（イメージ）→ 6 → 7 → [公開](README.md#公開前の確認と切替) |
| 既存の HTTPS 移行 | 1 → 2 → [既存環境の移行](README.md#既存環境の移行) → 7 の通常コマンドと手動配布を段階別に実施。3・6 は実行しない |
| Terraform 更新 | 1 → 2 → [7. アプリ更新](#7-アプリ更新) または [4. 分析基盤](#4-分析基盤) |
| アプリ再配布 | [5. 配布](#5-配布)（Batch は 2 → 5 → 7） |
| 公開の一時停止・再開 | 2 → [ALB の停止と再開](#alb-の停止と再開)。8 は実行しない |
| 承認済みの使い捨て環境の廃棄 | [2. CloudShell](#2-cloudshell) → [8. 削除](#8-削除) |

**失敗時は中止。** Terraform 実行中は CD を止め、変更・削除対象を確認してから `yes` を入力する。

## 1. ローカルで準備する

- 公開証明書を使う場合だけ [既存ゾーンと ACM の設定](README.md#公開証明書の準備)を行う。既定は無効。
- **既存の直接受信は廃止される。** [共有 ALB の切り替え](README.md#共有-alb-の切り替え)に従い、旧 `*_public_allowed_cidr` を除き、Batch の起動設定を更新する。ALB は既定で OFF。対応版の配布と監視先の確認後に有効化し、正常性を確認してから Alias を公開する。検証後は Alias、ALB の順に停止し、証明書と検証 CNAME を残す。
- 初回のみ [state 用 S3・権限・Parameter Store](README.md#事前準備初回のみ) を設定する。
- 各基盤の `environments/dev` に `terraform.tfvars` がなければ `terraform.tfvars.example` をコピーして作成する。
- アプリ側の `terraform.tfvars` で `db_master_password_parameter_version` を設定し、同じフォルダに [`https-egress.auto.tfvars.json`](README.md#https送信先の設定) を作成する。
- 新規・再作成時は全 `*_desired_count = 0`、`image_tag = "dev"`、`bootstrap_ecs_services = false`、`enable_bastion = false` にする。
- **共用 S3 の中身も破棄する dev のみ** `allow_dev_bucket_cleanup = true` を削除前に反映する。
- 分析時のみ `slack_team_id` と `slack_channel_id` を設定する。

リポジトリルートで [検査](README.md#反映前のチェック) を実行する（Bash）。

```bash
bash ha-tools/scripts/verification/terraform.sh --verbose --all
python3 ha-tools/scripts/verification/security.py iac
```

1. 検査成功後、`ha-infra/terraform/` の `01_applications` と、分析時のみ `02_analytics` をフォルダごと別々に ZIP 化する。
2. `terraform.tfvars`・アプリ側の `https-egress.auto.tfvars.json`・`backend.hcl`・既存の `.terraform.lock.hcl` を含め、`.terraform/`・state・バックアップ・plan・`application.auto.tfvars.json` を除外する。
3. 東京リージョンの CloudShell → **Actions → Upload file** で ZIP をアップロードし、既存フォルダを退避して展開する。

```bash
cd /home/cloudshell-user
unzip 01_applications.zip
```

分析時のみ `unzip 02_analytics.zip` を実行する。

## 2. CloudShell

Terraform 未導入時のみ実行する。

```bash
sudo dnf install -y dnf-plugins-core shadow-utils
sudo dnf config-manager --add-repo https://rpm.releases.hashicorp.com/AmazonLinux/hashicorp.repo
sudo dnf install -y terraform-1.17.3
```

セッションごとに実行し、AWS アカウントと Terraform 1.17.3 を確認する。

```bash
export AWS_REGION=ap-northeast-1 AWS_DEFAULT_REGION=ap-northeast-1 TF_WORKSPACE=default
export TF_PLUGIN_CACHE_DIR=/tmp/work/plugin-cache
APP_TF_DIR=/home/cloudshell-user/01_applications/environments/dev
ANALYTICS_TF_DIR=/home/cloudshell-user/02_analytics/environments/dev
mkdir -p "$TF_PLUGIN_CACHE_DIR"
aws sts get-caller-identity
terraform version
export TF_DATA_DIR=/tmp/work/application
cd "$APP_TF_DIR" && terraform init -backend-config=backend.hcl
```

## 3. アプリ基盤を新規作成する

ECS の 4 サービスが未作成の場合だけ実行する。

```bash
terraform validate &&
terraform plan  -var='bootstrap_ecs_services=true' -var='enable_bastion=true' &&
terraform apply -var='bootstrap_ecs_services=true' -var='enable_bastion=true'
```

## 4. 分析基盤

分析時のみ、今回のアプリ基盤の出力を渡して反映する。

```bash
export TF_DATA_DIR=/tmp/work/application
terraform -chdir="$APP_TF_DIR" output -json analytics_inputs > /tmp/work/application-inputs.json &&
  mv /tmp/work/application-inputs.json "$ANALYTICS_TF_DIR/application.auto.tfvars.json" &&
  export TF_DATA_DIR=/tmp/work/analytics &&
  cd "$ANALYTICS_TF_DIR" &&
  terraform init -backend-config=backend.hcl &&
  terraform validate && terraform plan && terraform apply
```

## 5. 配布

1. 東京リージョン → **CodePipeline** → 対象アプリと依存先 → 対象コミットを確認 → **変更のリリース**。新規 DB では Dashboard と API も配布する。
2. 実行成功、ECR タグと `image-uri.txt` の一致、常駐サービスの ECS タスク定義の更新を確認する。
3. Batch 使用時は `image-uri.txt` のタグをアプリ側の `terraform.tfvars` の `image_tag` に設定する。
4. 管理画面は[専用 S3・CloudFront への移行手順](README.md#管理画面の-https-配信)を確認する。現在は配信有効時の検査に High があり配布保留。ALB の停止中も `enable_root_front` と証明書は維持し、基盤全体を削除しない。

## 6. DB を初期設定する（RDS 作成ごと）

**ターミナル 1** で踏み台の SSM 接続を確認し、トンネルを開く。

```bash
export TF_DATA_DIR=/tmp/work/application
cd "$APP_TF_DIR"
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

**ターミナル 2** でマスターのパスワードを入力して接続する。

```bash
docker run --rm -it --network host mysql:9.7.4 \
  mysql --ssl-mode=REQUIRED -h 127.0.0.1 -P 13306 -u healthapp_master -p
```

MySQL で `<APP_DB_PASSWORD>` を Parameter Store のアプリ用パスワードに置き換えて実行する。

```sql
CREATE DATABASE IF NOT EXISTS work3g;
CREATE USER 'app_user'@'%' IDENTIFIED WITH caching_sha2_password BY '<APP_DB_PASSWORD>';
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, DROP, INDEX, REFERENCES ON work3g.* TO 'app_user'@'%';
exit
```

```bash
docker run --rm -it --network host mysql:9.7.4 \
  mysql --ssl-mode=REQUIRED -h 127.0.0.1 -P 13306 -u app_user -p work3g
```

接続確認後、ターミナル 2 で `exit` → ターミナル 1 で `Ctrl+C`。

## 7. アプリ更新

ターミナル 1 で `$APP_TF_DIR/terraform.tfvars` を編集する。以下は Dashboard と API のみ起動する例。 既存更新では現在の希望数・タグを維持する。管理画面のログイン試験には管理 API も起動する。

```hcl
bootstrap_ecs_services  = false
enable_bastion          = false
dashboard_desired_count = 1
api_desired_count       = 1
root_api_desired_count  = 0
track_desired_count     = 0
```

```bash
export TF_DATA_DIR=/tmp/work/application
cd "$APP_TF_DIR" && terraform validate && terraform plan && terraform apply
```

踏み台の撤去、ECS の実行数、CloudWatch Logs、ヘルスチェックを確認する。

### ALB の停止と再開

作業中は CD を止める。以下は 1 行ごとに `terraform.tfvars` を変更して手順 7 の通常コマンドを実行し、[対応する出力](REFERENCE.md#公開設定の入力と観測点)と実際の状態を照合する。

1. 初回公開・再開は両 ACM の状態と期限、検証 CNAME を確認し、検証用 CIDR、`publish_alb_dns=false`、`enable_public_alb=true` で新しい ALB を確認する。
2. 全 TG の正常性と拒否条件を確認後に `publish_alb_dns=true`。画面の初回公開は [専用 S3 への配布](README.md#管理画面の-https-配信)と `publish_root_front_dns=true` を別に実施する。
3. 停止時は通知と外部処理を止め、`publish_alb_dns=false`。DNS 伝播と処理終了を確認する。
4. `enable_public_alb=false`。ALB 関連だけを外し、直接受信なし、希望数・タグ・内部経路・画面・証明書の維持を確認する。画面だけではログインできない。再開時は 1 へ戻る。

[実機確認票](../../ha-docs/content/04_plans/1293/aws-checks.md)の期待結果を満たさなければ [障害時の切り戻し](README.md#障害時の切り戻し)に従う。

## 8. 削除

**ALB 停止時、または証明書・検証 CNAME・配信先・鍵・データ等を保持する場合は実行しない。** [廃棄条件](README.md#削除する場合)を確認する。

1. 手順 2 の実行後、AWS アカウント・東京リージョン・dev の `backend.hcl` を確認する。
2. CD・Batch・S3 への書き込みを止め、実行中のジョブと分析の終了を待つ。
3. **RDS・DynamoDB・ECR・共用 S3・ログ・キューを破棄してよいことを確認する。**

```bash
export TF_DATA_DIR=/tmp/work/application
terraform -chdir="$APP_TF_DIR" state show module.application.aws_s3_bucket.app_data | grep force_destroy
BUCKET=$(terraform -chdir="$APP_TF_DIR" output -raw app_data_bucket_name)
OWNER=$(aws sts get-caller-identity --query Account --output text)
aws s3api list-objects-v2 --bucket "$BUCKET" --expected-bucket-owner "$OWNER" \
  --max-keys 1 --no-paginate --query KeyCount --output text
```

確認失敗時、または `force_destroy = false` で件数が `1` の場合は中止する。全件削除を許可する場合は手順 7 で `allow_dev_bucket_cleanup = true` を反映し、再確認する。

**分析基盤がある場合のみ先に削除する。** `state list` が空になるまでアプリ基盤の削除に進まない。

```bash
export TF_DATA_DIR=/tmp/work/analytics
cd "$ANALYTICS_TF_DIR" && terraform init -backend-config=backend.hcl &&
terraform plan -destroy && terraform destroy && terraform state list
```

**アプリ基盤を削除する。**

```bash
export TF_DATA_DIR=/tmp/work/application
cd "$APP_TF_DIR" &&
terraform plan -destroy && terraform destroy && terraform state list
```

state が空であること、RDS・ECS タスク・踏み台・EBS・パブリック IPv4・共用 S3 の削除、KMS キーの削除予約を確認する。
