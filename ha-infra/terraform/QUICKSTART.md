# dev の構築・更新・削除

**現在は HTTPS 配布保留中。** 手順 1 の検査まで進める。公開時の Critical・High、設計書の npm High、IAM の実効権限について、[修正・再検査または期限付きの例外承認](../../ha-docs/content/04_plans/1293/security.md#機械検査とリリース条件)と作業承認を確認するまで、AWS への反映・配布は行わない。

## 実行環境

東京リージョン（`ap-northeast-1`）で、次の 2 つだけを使う。

| 実行環境 | 作業 |
| --- | --- |
| **AWS CloudShell（Bash）** | Terraform の検査・初期化・構築・更新・削除と出力の確認。本文のコマンド枠はすべて CloudShell で実行する |
| **AWS CodePipeline** | Web アプリ（一般 API・管理 API・Track・Dashboard）の ECS デプロイ。[`ha-infra/cd`](../cd/README.md) のビルド仕様とデプロイスクリプトを使う |

CloudShell は[無操作で約 20〜30 分、操作中でも約 12 時間でセッションが終了する](https://docs.aws.amazon.com/cloudshell/latest/userguide/limits.html#session-lifecycle-limitations)。ビルド、ECR への登録、ECS の更新と安定化待ちは CodePipeline に任せる。CloudShell が切れても、配布状況は CodePipeline の同じ実行 ID で確認する。

| やりたいこと | 開く手順 |
| --- | --- |
| dev を新規構築する・`terraform destroy` 後に再構築する | [1](#1-terraform-の準備と検査) → [2](#2-cloudshell-で初期化する) → [3](#3-アプリ基盤を新規作成する) → [4](#4-分析基盤)（分析時のみ）→ [5](#5-配布) → [6](#6-db-を初期設定するrds-作成ごと) → [7](#7-アプリ更新) の順。**8 は実行しない** |
| Terraform の設定を変更する | [2](#2-cloudshell-で初期化する) → [通常更新](#通常更新)。定義を差し替える場合は [1](#1-terraform-の準備と検査) から |
| Web アプリだけを再配布する | [5. 配布](#5-配布) で対象の CodePipeline を実行する |
| Batch を再配布する | [5](#5-配布) → [2](#2-cloudshell-で初期化する) → Batch のタグを[通常更新](#通常更新) |
| 分析基盤だけを更新する | [2](#2-cloudshell-で初期化する) → [4](#4-分析基盤) |
| 起動済みの環境で Batch を動かす | [2](#2-cloudshell-で初期化する) → [Batch の起動](#batch-の起動) |
| HTTPS の確認を終える・もう一度開く | [2](#2-cloudshell-で初期化する) → [ALB の停止と再開](#alb-の停止と再開) |
| 廃棄を承認された使い捨て環境を消す | [2](#2-cloudshell-で初期化する) → [8. 削除](#8-削除) |

**手順 7 の順番**　[4 サービス](#常駐-4-サービスの起動) → [Batch](#batch-の起動) → [証明書](#証明書を発行する) → [ALB](#alb-を作る) → [管理画面](#管理画面の配布) → [DNS・動作確認](#dns-の公開と動作確認)

**進め方**　コマンドは枠ごとに貼り付ける。設定例はファイル内の同名項目を置き換え、追記して重複させない。`example.com`、文書用 IP、`<...>` は実際の値に替える。失敗・権限不足・想定外の変更があれば中止。パスワード、トークン、State、plan を Git や作業記録に載せない。

## 1. Terraform の準備と検査

### CloudShell 起動時に Terraform をインストールする

AWS マネジメントコンソールで dev のアカウントと東京を選び、画面上部の端末アイコンから[標準の CloudShell](https://docs.aws.amazon.com/cloudshell/latest/userguide/getting-started.html) を開く。[VPC 環境](https://docs.aws.amazon.com/cloudshell/latest/userguide/using-cshell-in-vpc.html)では `Actions → Upload file` を使えない。

**起動・再接続のたびに次の枠を実行する。** [ホームディレクトリ](https://docs.aws.amazon.com/cloudshell/latest/userguide/limits.html#persistent-storage-limitations)にファイルが残っていても、追加したパッケージや `/tmp` の内容は失われることがある。Terraform がなければ [HashiCorp の Amazon Linux 用リポジトリ](https://developer.hashicorp.com/terraform/install)から両基盤の `versions.tf` が指定する版をインストールする。

```bash
export AWS_REGION=ap-northeast-1 AWS_DEFAULT_REGION=ap-northeast-1 AWS_PAGER=""
export TF_WORKSPACE=default TF_PLUGIN_CACHE_DIR=/tmp/work/plugin-cache
TF_ROOT="$HOME/terraform"
APP_TF_DIR="$TF_ROOT/01_applications/environments/dev"
ANALYTICS_TF_DIR="$TF_ROOT/02_analytics/environments/dev"
(
  set -e
  aws sts get-caller-identity --query Account --output text
  mkdir -p "$TF_PLUGIN_CACHE_DIR"
  sudo dnf install -y unzip nano jq
  if ! command -v terraform >/dev/null; then
    sudo dnf install -y dnf-plugins-core shadow-utils
    sudo dnf config-manager --add-repo https://rpm.releases.hashicorp.com/AmazonLinux/hashicorp.repo
    sudo dnf install -y terraform-1.17.3
  fi
  terraform version
)
```

dev のアカウント ID と **`Terraform v1.17.3`** を確認する。別の版が表示されたら中止する。同じ検査済みの定義と設定を使う場合は、ZIP を再展開せず[手順 2](#2-cloudshell-で初期化する)へ進む。

### terraform.zip をアップロードして展開する

1. テスト済みの対象コミットで `ha-infra` を開き、**`terraform` フォルダをフォルダ名ごと圧縮**して `terraform.zip` を作る。`01_applications` と `02_analytics` は同じ ZIP に入れる。`ha-infra/cd` は CodePipeline が取得する。
2. ZIP を開いて次の階層を確認する。両方の `dev/` に `*.tf`、`backend.hcl`、`terraform.tfvars.example` が必要。`.terraform/`、State、バックアップ、plan、実値の `*.tfvars`・`*.tfvars.json`、`.env` は含めない。実値は展開後に設定する。

```text
terraform.zip
└── terraform/
    ├── .tflint.hcl
    ├── 01_applications/
    │   ├── environments/dev/
    │   └── modules/
    └── 02_analytics/
        ├── environments/dev/
        └── modules/
```

3. **差し替え時だけ**、CloudShell の `Actions → Download file` で最新の `terraform.tfvars`、送信先 JSON、`backend.hcl`、`.terraform.lock.hcl` を安全な場所に保管する。旧手順で `$HOME/01_applications`・`$HOME/02_analytics` に展開した場合はそちらも確認する。次の枠で前回のフォルダと ZIP を退避し、表示された保存先を控える。

```bash
(
  set -e
  cd "$HOME"
  backup=$(mktemp -d "$HOME/dev-backup.XXXXXXXX")
  for item in terraform terraform.zip; do
    if [ -e "$item" ]; then mv "$item" "$backup/"; fi
  done
  echo "$backup"
)
```

4. CloudShell の [Actions → Upload file](https://docs.aws.amazon.com/cloudshell/latest/userguide/multiple-files-upload-download.html) で `terraform.zip` をアップロードする。次の枠で `$HOME/terraform/` に展開し、両方の `versions.tf` と `.tflint.hcl` が表示されることを確認する。既存の `terraform/` がある場合は 3 に戻る。

```bash
cd "$HOME" && test ! -e terraform &&
unzip terraform.zip &&
ls -l "$APP_TF_DIR/versions.tf" "$ANALYTICS_TF_DIR/versions.tf" "$TF_ROOT/.tflint.hcl"
```

### CloudShell で配布前の検査をする

ZIP にリポジトリ共通の検査スクリプトは含まれない。CloudShell（Linux x86_64）で [TFLint 0.66.0](https://github.com/terraform-linters/tflint/releases/tag/v0.66.0) と [Trivy 0.77.0](../../ha-tools/scripts/verification/install-trivy.sh) を準備する。両方のチェックサムが `OK` になったことを確認する。

```bash
tools_dir=$(mktemp -d)
(
  set -eu
  test "$(uname -m)" = x86_64
  cd "${tools_dir:?}"
  curl -fsSL https://github.com/terraform-linters/tflint/releases/download/v0.66.0/tflint_linux_amd64.zip -o tflint.zip
  echo '22be11cadc25cd02401e94c0ccc91aa63467debb8485c2a755d98f4c0a9d1e2e  tflint.zip' | sha256sum -c -
  unzip -q tflint.zip tflint
  curl -fsSL https://github.com/aquasecurity/trivy/releases/download/v0.77.0/trivy_0.77.0_Linux-64bit.tar.gz -o trivy.tar.gz
  echo 'c9504e6ff8184b91e8e7266c84ad8538f76347f1e5488e07cb083855883cd9a6  trivy.tar.gz' | sha256sum -c -
  tar -xzf trivy.tar.gz trivy
)
```

[共通の検査処理](../../ha-tools/scripts/verification/terraform.sh)と同じく、`.tf` だけを一時コピーし、State に接続せず両基盤を検査する。各基盤の `environments/dev` と `modules` で計 4 件の `PASS` を確認する。

```bash
(
  set -e
  unset TF_DATA_DIR
  work=$(mktemp -d)
  for stack in 01_applications 02_analytics; do
    for dir in environments/dev modules; do
      dest="$work/$stack/$dir"
      mkdir -p "$dest"
      cp "$TF_ROOT/$stack/$dir/"*.tf "$TF_ROOT/.tflint.hcl" "$dest/"
    done
    terraform -chdir="$work/$stack" fmt -check -recursive
    dev="$work/$stack/environments/dev"
    terraform -chdir="$dev" init -backend=false -input=false
    terraform -chdir="$dev" validate
    for dir in environments/dev modules; do
      "$tools_dir/tflint" --chdir="$work/$stack/$dir"
      echo "PASS $stack/$dir"
    done
  done
)
```

ALB・両 API・管理画面を有効にした構成も検査する。次の枠は例のまま使う。

```bash
(
  set -eu
  work=$(mktemp -d)
  cd "$HOME"
  cp "$TF_ROOT/01_applications/modules/"*.tf "$work/"
  cat > "$work/terraform.tfvars" <<'EOF'
enable_public_certificates = true
environment_domain = "dev.example.com"
public_zone_id = "ZEXAMPLE"
enable_public_alb = true
publish_alb_dns = true
alb_ingress_cidrs = ["192.0.2.0/24"]
root_api_allowed_cidrs = ["192.0.2.4/32"]
enable_public_api = true
api_allowed_cidrs = ["192.0.2.8/32"]
enable_root_front = true
publish_root_front_dns = true
https_egress_cidrs = { ecs = ["192.0.2.0/28"], java = [], bastion = [] }
EOF
  mkdir -p target/security
  "$tools_dir/trivy" config --tf-vars="$work/terraform.tfvars" --ignorefile= --exit-code=10 \
    --include-non-failures --format=json --output target/security/dev-public.json "$work"
)
```

CloudShell で `$HOME/target/security/dev-public.json` を確認する。終了コード 10 は指摘あり。別途、同じコミットの[検査レポート](../../.github/workflows/security.yml)で、既定の両基盤と CloudFormation（`trivy-iac`）、npm（`security-npm`）、Python（`security-python`）の結果を確認する。PR の検査だけでは npm・Python のレポートは揃わない。

Medium の対応要否と Low を記録する。検査異常・未実施・重要度不明・未解決の配布停止条件があれば、ここで止める。[検査と判定](../../ha-docs/verification.md#脆弱性検査)・[費用の目安](../../ha-docs/content/04_plans/1293/cost.md)も確認する。

### AWS で初回の準備をする

作成済みのものは選択して設定を確認する。既存の値を初期化しない。

1. 右上で dev のアカウント ID と東京を確認する。管理者に [State のポリシー例](state-backend-policy.example.json)と [配布権限](../cd/README.md#iam-の差分)を渡す。CloudShell の実行者に dev の Terraform 操作、SSM 接続、ECS 単発実行と対象ロールの引き渡し、ログ参照を依頼する。配布担当には CodePipeline の実行・参照と ECR の参照を依頼する。
2. **CodePipeline → パイプライン** で対象のソース、ブランチ、トリガー、ロール、前回成功した版を控える。自動実行を止め、進行中の配布・Batch の終了を待つ。以降、Terraform 実行中は配布や台数変更をしない。
3. **Route 53 → 登録済みドメイン** を開く。未取得の場合だけ費用・更新設定を確認して「ドメインの登録」を行い、確認メールに対応する。登録済みなら再購入しない。
4. **Route 53 → ホストゾーン** で対象のパブリックゾーンを開く。登録先のネームサーバーとゾーンの NS が一致することを確認する。子ゾーンを使う場合は親からの委任を確認する。同名ゾーンを重ねて作らない。ゾーン ID と環境ドメイン（例 `dev.example.com`）を控える。`dashboard`、`api`、`root-api`、`root` の既存レコード・CloudFront の別名と競合する場合は中止する。
5. **S3 → 汎用バケット → バケットを作成**。新規なら東京で State 専用のバケットを用意し、パブリックアクセスをすべてブロック、バージョニング有効、暗号化 SSE-S3 を選ぶ。初めて有効にしたら 15 分待つ。既定名 `healthinfo-tfstate` が取得できない場合は新規環境専用の一意な名前を選び、手順 2 の両 `backend.hcl` と権限のバケット名を合わせる。既存環境の保存先は変更しない。
6. **Systems Manager → パラメータストア → パラメータの作成**。下表を 1 件ずつ登録・確認する。既定の `project_name = "ha-project"`、`app_env = "dev"` を使う例。マスターパスワードのバージョン番号を控える。

| 名前 | 入れる値 |
| --- | --- |
| `/ha-project-dev/db/master/password` | SecureString。RDS 管理者用のパスワード |
| `/ha-project-dev/db/app/password` | SecureString。別のアプリ用パスワード。手順 6 でも同じ値を使う |
| `/ha-project-dev/ha-track/django-secret-key` | SecureString。dev 専用の Django 秘密鍵 |
| `/ha-project-dev/ha-track/signing-key` | SecureString。Batch と Track で共有する専用の乱数 32 バイト以上を 16 進表記にした値 |
| `/dev/crypt_key`、`/dev/crypt_mode`、`/dev/crypt_shift` | 各 SecureString。アプリ管理者から受け取った dev の暗号設定。既存値を変更しない |
| `/dev/system_mailaddress` | 試験用の送信元。SES の「検証済み ID」で確認する。サンドボックスでは試験用受信先も確認する |
| `/dev/slack_token` | [Slack 接続設定](../../ha-business/src/main/java/jp/co/ha/business/api/slack/SlackConnectionData.java)の JSON。試験用チャンネルと認証情報の保護・取得方法を管理者と確認する |

**通知設定に注意。** 現行の [Java の取得処理](../../ha-common/src/main/java/jp/co/ha/common/aws/AwsSystemsManagerComponent.java)は `slack_token` と `system_mailaddress` に復号を指定しない。Slack の秘密値を平文で新規登録しない。安全に取得できる設定が未整備なら通知を伴う試験を止める。

### CloudShell で設定ファイルを作る

**既存環境では最新の設定を引き継ぐ。** 退避した各基盤の `terraform.tfvars`、`.terraform.lock.hcl`、アプリ側の `https-egress.auto.tfvars.json` を対応する `environments/dev/` に戻す。`backend.hcl` も退避前と同じ保存先に合わせる。既存の設定を復元できない場合は中止する。分析側の `application.auto.tfvars.json` は[手順 4](#4-分析基盤)で今回のアプリ基盤から再生成する。

新規の場合は次を実行する。`nano` は `Ctrl+O` → `Enter` で保存し、`Ctrl+X` で閉じる。

```bash
cd "$APP_TF_DIR" && test ! -e terraform.tfvars && cp terraform.tfvars.example terraform.tfvars
nano "$APP_TF_DIR/terraform.tfvars"
```

1. `db_master_password_parameter_version` に先ほどの番号を入れる。
2. 新規は 4 つの `*_desired_count` をすべて `0`、`image_tag = "dev"` にする。`bootstrap_ecs_services`、`enable_bastion`、`allow_dev_bucket_cleanup`、すべての公開・証明書スイッチを `false` にする。ドメイン・ゾーンはまだ空にする。
3. `nano "$APP_TF_DIR/https-egress.auto.tfvars.json"` で次のファイルを作る。以下の IP はすべて、ネットワーク管理者と確認した**送信先**の IPv4 CIDR に置き換える。接続元の IP はここに入れない。

```json
{
  "https_egress_cidrs": {
    "ecs": ["192.0.2.0/28"],
    "java": ["198.51.100.10/32"],
    "bastion": ["203.0.113.0/28"]
  }
}
```

| 項目 | TCP 443 で許可する送信先 |
| --- | --- |
| `ecs` | ECR API・レジストリ、CloudWatch Logs、Parameter Store など。必ず指定 |
| `java` | 上記以外の SQS、SES、計算 API、Slack など。追加分がなければ `[]` |
| `bastion` | SSM、SSM Messages など。DB 初期設定では必ず指定 |

各 CIDR は `/8`〜`/32`。東京の S3 と Track 用 DynamoDB は自動設定。宛先やルール数が不明なら [送信先の設定](README.md#https送信先の設定)を確認してから進む。

分析も行う場合だけ次を実行し、`02_analytics/environments/dev/terraform.tfvars` の `slack_team_id` と `slack_channel_id` を置き換える。Amazon Q で対象の Slack ワークスペースを認可し、チャンネルに招待する。

```bash
cd "$ANALYTICS_TF_DIR" && test ! -e terraform.tfvars && cp terraform.tfvars.example terraform.tfvars
nano "$ANALYTICS_TF_DIR/terraform.tfvars"
```

## 2. CloudShell で初期化する

**新しいセッションでは、必ず [Terraform のインストールと環境変数の設定](#cloudshell-起動時に-terraform-をインストールする)から始める。** 定義や設定が消えている場合は [ZIP の展開](#terraformzip-をアップロードして展開する)からやり直す。以降は同じ CloudShell ターミナル 1 を使い、[通常更新](#通常更新)のコマンド登録まで実行する。

```bash
export TF_DATA_DIR=/tmp/work/application
cd "$APP_TF_DIR" && cat backend.hcl
```

1. dev のアカウント ID、`Terraform v1.17.3`、State バケット、`dev/application/terraform.tfstate`、東京、`encrypt = true`、`use_lockfile = true` を確認する。
2. 新規でバケット名を変えた場合だけ `nano "$APP_TF_DIR/backend.hcl"` で `bucket` を修正する。分析時は `nano "$ANALYTICS_TF_DIR/backend.hcl"` も確認する。そちらのキーは `dev/analytics/terraform.tfstate`。
3. 次を実行する。`Terraform has been successfully initialized!`、AWS Provider 6.75.0、`default` を確認する。State のコピーや移行を求められたら中止する。

```bash
cd "$APP_TF_DIR" && terraform init -backend-config=backend.hcl && terraform workspace show
```

4. S3 → State バケット → `dev/application/` を開く。`terraform.tfstate` がある場合だけ `terraform state list` を実行する。新規は State 未作成または空で、ECS に対象 4 サービスがないことを確認する。**既存なのに空、または一部だけ存在する場合は中止**。アクセス拒否を未作成扱いにしない。

### 通常更新

以下の枠を実行して、このターミナルで使うコマンドを登録する。登録だけでは反映されない。**`plan` の開始から `apply` の完了まで CodePipeline の配布を止め、希望数を別経路で変更しない。** CloudShell が切れたら、[手順 2](#2-cloudshell-で初期化する)で初期化後、直前の処理が終了したことと State・実リソースの状態を確認する。反映・削除コマンドをそのまま再実行しない。

```bash
edit_dev() {
  nano "$APP_TF_DIR/terraform.tfvars"
}
update_dev() {
  export TF_DATA_DIR=/tmp/work/application
  cd "$APP_TF_DIR" && terraform validate && terraform plan && terraform apply
}
```

以降「通常更新」と書かれた箇所では次の順で操作する。

1. `edit_dev` を実行する。`Ctrl+W` → 項目名 → `Enter` で検索し、行頭に `#` がない設定行だけを変更する。`bootstrap_ecs_services = false` を確認し、`Ctrl+O` → `Enter` → `Ctrl+X` で保存して閉じる。
2. `update_dev` を実行する。`plan` と `apply` の両方で差分を確認する。
3. 変更が予定どおりなら確認欄に `yes` と入力する。既存 DB・VPC・ECR・ECS サービス・S3 の置換、予定外の削除、イメージや台数の逆戻りがあれば `no` で止める。
4. `Apply complete!` または `No changes.` を確認する。ECS の更新時はタスクの切替完了まで待つ。

## 3. アプリ基盤を新規作成する

**4 サービスとも未作成の新規環境限定。** CloudShell で RDS の提供状況を確認する。

```bash
aws rds describe-orderable-db-instance-options --engine mysql --engine-version 9.7.4 \
  --db-instance-class db.t3.micro --query 'OrderableDBInstanceOptions[].StorageType' --output text
```

`gp3` がなければ中止して、[RDS のバージョンとクラス](REFERENCE.md#rds-mysql-の新規作成と既存-db-の扱い)を確認する。手順 1 の設定を確認し、**この 1 回だけ**次を実行する。

```bash
terraform validate &&
terraform plan  -var='bootstrap_ecs_services=true' -var='enable_bastion=true' &&
terraform apply -var='bootstrap_ecs_services=true' -var='enable_bastion=true'
```

作成対象だけで削除・置換がなければ `yes` を入力する。`Apply complete!` の後、次を実行する。

```bash
terraform output -raw cluster_name
terraform output public_endpoints
terraform output -raw bastion_instance_id
```

ECS → クラスター → 表示された名前 → サービスで 4 件が希望数 0、公開 URL は空、踏み台の ID は `i-` で始まることを確認する。ここから先は初回オプションを付けない。

## 4. 分析基盤

**月次 CSV の Athena 集計・Slack 通知を試す場合だけ実行。** 画面・API・単発 Batch の確認だけなら手順 5 に進む。

CloudShell で `cat "$ANALYTICS_TF_DIR/backend.hcl"` を実行し、分析用の保存先を確認する。アプリ基盤を作り直した場合も次の枠を実行する。

```bash
(
  set -e
  export TF_DATA_DIR=/tmp/work/application
  terraform -chdir="$APP_TF_DIR" output -json analytics_inputs > /tmp/work/application-inputs.json
  mv /tmp/work/application-inputs.json "$ANALYTICS_TF_DIR/application.auto.tfvars.json"
  export TF_DATA_DIR=/tmp/work/analytics
  cd "$ANALYTICS_TF_DIR"
  terraform init -backend-config=backend.hcl
  terraform validate && terraform plan && terraform apply &&
    terraform output -raw healthinfo_analysis_state_machine_name
)
```

予定どおりなら `yes` を入力する。Step Functions に表示された名前のステートマシンがあることを確認する。次の手順はアプリ側のターミナルで続ける。

## 5. 配布

### 計算 API を確認する

計算 API は ECS 配布の対象外。東京の **CloudFormation → スタック → calc-api → 出力** で、配布済みの `ApiUrl` と [Java の dev 設定](../../ha-business/src/main/resources/dev/healthInfo.properties)の `healthinfo.node.api.url` が末尾の `/dev/` まで一致することを確認する。未配布・不一致ならここで止め、[計算 API の配布設定](../../ha-calc-api/README.md#codebuildの設定)を確認する。

### CodePipeline で常駐 4 サービスをデプロイする

**初回・再配布ともに CodePipeline から実行する。** [`ha-infra/cd`](../cd/README.md#切替と実機確認) はパイプラインのソースから取得する。CodeBuild がイメージをビルド・検査して ECR に登録し、後段の Commands が [`deploy_ecs.py`](../cd/deploy_ecs.py) でサービスを更新する。CloudShell ではデプロイスクリプトを実行しない。

**パイプライン設定済みの再配布**は、配布先に変更がなければ[リリースと結果確認](#リリースと結果確認)へ進む。初回や基盤の再作成時は、[手順 2](#2-cloudshell-で初期化する)を済ませた CloudShell で配布先を確認する。

```bash
cd "$APP_TF_DIR" && terraform output -raw cluster_name
for app in api dashboard root_api track batch; do
  printf '\n%s ECR: ' "$app"
  terraform output -raw "${app}_ecr_repository_url"
  if [ "$app" != batch ]; then
    printf '\nECS: '
    terraform output -raw "${app}_service_name"
  fi
done
echo
```

**CodePipeline の Build ステージ**で使う 5 件を **CodeBuild → ビルドプロジェクト** で設定する。プロジェクト単独では起動しない。

- ソースと成果物を CodePipeline、環境を Docker が動く Linux x86_64、特権モードを ON にする。イメージ作成用のロールに対象 ECR への push を許可する。
- `ECR_REPOSITORY_URI` に上記の各 ECR の値をタグなしで入れる。ビルド仕様は表のフルパスを指定する。

| 対象と出力の接頭辞 | ビルド仕様 | CodePipeline の Commands 専用コマンド |
| --- | --- | --- |
| 一般 API `api` | `ha-infra/cd/buildspec-ha-api-cd-dev.yml` | `bash ha-infra/cd/deploy-ha-api-dev.sh` |
| 管理 API `root_api` | `ha-infra/cd/buildspec-ha-root-api-cd-dev.yml` | `bash ha-infra/cd/deploy-ha-root-api-dev.sh` |
| Track `track` | `ha-infra/cd/buildspec-ha-track-cd-dev.yml` | `bash ha-infra/cd/deploy-ha-track-dev.sh` |
| Dashboard `dashboard` | `ha-infra/cd/buildspec-ha-dashboard-cd-dev.yml` | `bash ha-infra/cd/deploy-ha-dashboard-dev.sh` |
| Batch `batch` | `ha-infra/cd/buildspec-ha-batch-cd-dev.yml` | なし。タグを手順 7 で反映 |

**CodePipeline → パイプライン** で各対象を開き「編集」。新規は「パイプラインを作成」からカスタムパイプラインを選ぶ。各対象に次のステージを設定する。

1. [Commands を使える V2](https://docs.aws.amazon.com/codepipeline/latest/userguide/action-reference-Commands.html) を使用する。同じ配布先では実行を直列化する。自動起動は止めておく。
2. Source は承認した GitHub 接続、リポジトリ、ブランチを選ぶ。出力を ZIP の `Source` にする。
3. Build は CodeBuild → 表の対象プロジェクト。入力 `Source`、出力 `Image`。
4. 常駐 4 件だけ、後段の Commands に入力 `Image`、表のコマンド、`AWS_DEFAULT_REGION=ap-northeast-1`、`ECS_CLUSTER_NAME` にクラスター名、`ECS_SERVICE_NAME` に各 ECS 名を設定する。Bash、Python 3.11 以上、AWS CLI v2 を確認する。
   - **IAM → ロール** で Commands の実行ロールを開く。対象サービスの参照・更新、タスク定義の参照・登録・タグ付け、対象の実行ロールとタスクロールだけの `iam:PassRole` を [権限一覧](README.md#5-1-コンテナイメージをecrへ登録する)と照合する。
   - Dashboard・両 API には [タスクとターゲットの参照権限](../cd/README.md#iam-の差分)も確認する。権限が足りなければ対象ロール名と拒否された操作を管理者に伝える。

### リリースと結果確認

1. Terraform の反映が完了していることを確認する。**CodePipeline → パイプライン** で対象コミットを確認し、「変更のリリース」を選ぶ。初回は上表の順、再配布では対象だけを実行する。同じ版の実行中は再起動しない。ECR を再作成した場合は以前の成功履歴があっても再配布する。
2. パイプラインの実行 ID を控える。各実行が **Succeeded** になってから次へ進む。Build 出力 `Image` の `image-uri.txt` と ECR のタグを照合する。
3. **常駐 4 サービス**は ECS → サービスのタスク定義でイメージを確認する。希望数 0 の `revision prepared` は配布準備完了で、起動確認は手順 7 で行う。稼働中なら [Commands の判定](../cd/README.md#切替と実機確認)を確認する。アプリだけの再配布はここで完了し、Terraform の `image_tag` は変更しない。
4. **Batch** は ECR 登録まで。`image-uri.txt` の最後の `:` より後ろの `dev-...` を控える。新規構築では手順 6 → 7 へ進む。既存環境で Batch を再配布した場合は CloudShell の [手順 2](#2-cloudshell-で初期化する) → [通常更新](#通常更新)で `image_tag` だけを変更する。

## 6. DB を初期設定する（RDS 作成ごと）

**新しく作った空の RDS に 1 回だけ実行。** 配布中に CloudShell が終了した場合は、[手順 2](#2-cloudshell-で初期化する)から再開する。パイプラインの再実行は不要。以下は設定例の DB 名 `work3g`、管理者 `healthapp_master`、アプリユーザー `app_user` を使う。変更した場合はコマンドと SQL も合わせる。東京の [CloudShell 環境](https://docs.aws.amazon.com/cloudshell/latest/userguide/vm-specs.html)で `docker version` を実行し、Client と Server の両方を確認する。

**CloudShell ターミナル 1** で次を実行する。最後に `Online` と出るまで待つ。出ない場合は EC2 の踏み台の状態、SSM 権限、送信先を確認する。

```bash
cd "$APP_TF_DIR"
DB_HOST=$(terraform output -raw db_endpoint_address)
DB_PORT=$(terraform output -raw db_port)
BASTION_ID=$(terraform output -raw bastion_instance_id)
aws ssm describe-instance-information --filters "Key=InstanceIds,Values=$BASTION_ID" \
  --query 'InstanceInformationList[].PingStatus' --output text
```

[SSM トンネル](https://docs.aws.amazon.com/systems-manager/latest/userguide/session-manager-working-with-sessions-start.html)を開く。`13306` の接続待ちになったら、そのまま開いておく。

```bash
if ! command -v session-manager-plugin >/dev/null; then
  case "$(uname -m)" in
    x86_64) PLUGIN_ARCH=linux_64bit ;;
    aarch64) PLUGIN_ARCH=linux_arm64 ;;
  esac
  sudo dnf install -y "https://s3.amazonaws.com/session-manager-downloads/plugin/latest/$PLUGIN_ARCH/session-manager-plugin.rpm"
fi
aws ssm start-session --target "$BASTION_ID" \
  --document-name AWS-StartPortForwardingSessionToRemoteHost \
  --parameters "{\"host\":[\"$DB_HOST\"],\"portNumber\":[\"$DB_PORT\"],\"localPortNumber\":[\"13306\"]}"
```

**CloudShell の同じ環境で「＋」からターミナル 2** を開く。次を実行し、`Enter password:` でマスターのパスワードを入力する。

```bash
docker run --rm -it --network host -e MYSQL_HISTFILE=/dev/null mysql:9.7.4 \
  mysql --ssl-mode=REQUIRED -h 127.0.0.1 -P 13306 -u healthapp_master -p
```

`mysql>` が出たら、以下を 1 行ずつ実行する。`<APP_DB_PASSWORD>` だけを Parameter Store のアプリ用パスワードに置き換える。画面共有・録画を止める。ユーザーが既にある場合は作り直さず中止する。

```sql
CREATE DATABASE IF NOT EXISTS work3g;
CREATE USER 'app_user'@'%' IDENTIFIED WITH caching_sha2_password BY '<APP_DB_PASSWORD>';
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, DROP, INDEX, REFERENCES ON work3g.* TO 'app_user'@'%';
exit
```

ターミナル 2 で次を実行し、アプリ用パスワードを入力する。

```bash
docker run --rm -it --network host mysql:9.7.4 \
  mysql --ssl-mode=REQUIRED -h 127.0.0.1 -P 13306 -u app_user -p work3g
```

`mysql>` で次を実行する。`work3g` と空でない TLS のバージョン・暗号スイートを確認する。

```sql
SELECT DATABASE();
SHOW SESSION STATUS WHERE Variable_name IN ('Ssl_version', 'Ssl_cipher');
exit
```

ターミナル 1 に戻り `Ctrl+C` でトンネルを閉じる。以降はターミナル 1 で進める。

## 7. アプリ更新

### 常駐 4 サービスの起動

[手順 5](#5-配布)で配布したイメージを使い、CloudShell の Terraform で希望数を変更する。通常更新では [ECS サービスが使用中のイメージ](01_applications/modules/ecs.tf)を引き継ぐ。[`image_tag`](01_applications/modules/locals.tf) は Batch 専用。

1. 新規は `edit_dev` を実行し、下記の項目を変更する。`image_tag` は手順 5 で控えた Batch のタグに替える。**初回は Dashboard だけを起動**する。

```hcl
bootstrap_ecs_services  = false
enable_bastion          = false
image_tag               = "dev-<BatchのタグのUUID>"
dashboard_desired_count = 1
api_desired_count       = 0
root_api_desired_count  = 0
track_desired_count     = 0
```

2. 保存して `update_dev` を実行する。踏み台関連の撤去、Batch のタスク定義と Dashboard の台数を確認する。CloudWatch → ロググループ → `/ecs/ha-project-dev/ha-dashboard` の最新ストリームで Flyway の成功とアプリ起動を確認する。
3. 次の 4 項目で [通常更新](#通常更新)する。既存環境は合意した台数・タグを維持し、初回の 0 に戻さない。

```hcl
dashboard_desired_count = 1
api_desired_count       = 1
root_api_desired_count  = 1
track_desired_count     = 1
```

4. CloudShell で次を実行する。先頭からサービス名・希望数・稼働数・準備中の数。4 行すべて `1  1  0` になるまで待つ。

```bash
CLUSTER=$(terraform output -raw cluster_name)
aws ecs describe-services --cluster "$CLUSTER" --services \
  "$(terraform output -raw dashboard_service_name)" "$(terraform output -raw api_service_name)" \
  "$(terraform output -raw root_api_service_name)" "$(terraform output -raw track_service_name)" \
  --query 'services[].[serviceName,desiredCount,runningCount,pendingCount]' --output table
```

5. ECS → クラスター → 各サービス → デプロイで対象の版に切り替わったことを確認する。台数が揃わなければ「イベント」、停止タスクの理由、CloudWatch の各 `/ecs/ha-project-dev/ha-...` を開く。古いタグ、DB、SSM、送信許可先を確認する。
6. 次の Batch で両 API の内部疎通を確認する。Track は署名付きの連携で別に確認する。[接続別の TLS 確認](REFERENCE.md#実機での判定)を行う。手順 6 の接続結果だけで各アプリの DB 接続を合格にしない。

### Batch の起動

配布済みの Batch を東京の CloudShell から単発タスクとして実行する。API と管理 API の起動、DB 初期設定、Batch タグの反映、試験用 Slack・メール送信先を確認する。ALB は停止中でもよい。

1. 次の枠で [単発タスクの起動コマンド](REFERENCE.md#ha-batch起動)を表示する。この時点では起動しない。

```bash
cd "$APP_TF_DIR" && terraform output -raw batch_run_command
echo
```

2. 出力の `JOB_NAME=healthCheckBatchJob` から末尾までをコピーする。`aws ecs run-task` に最新のタスク定義、サブネット、セキュリティグループ 3 個があることを確認する。以前のコマンドを使い回さない。
3. **同じ CloudShell にコピーした 1 行を貼り付けて実行**する。`failures` が空であることを確認し、`tasks` の `taskArn` を控える。同じコマンドを再実行すると新しいジョブになる。
4. 次を実行し、入力欄にその ARN を貼り付ける。完了まで待つ。

```bash
read -r -p "taskArn: " TASK_ARN
CLUSTER=$(terraform output -raw cluster_name)
aws ecs wait tasks-stopped --cluster "$CLUSTER" --tasks "$TASK_ARN" &&
aws ecs describe-tasks --cluster "$CLUSTER" --tasks "$TASK_ARN" \
  --query 'tasks[].containers[].[name,lastStatus,exitCode]' --output table
terraform output -raw batch_log_group_name
```

5. `BatchContainer / STOPPED / 0` を確認する。CloudWatch → ロググループ → 表示されたグループ名で、ARN 末尾のタスク ID を含むストリームを開く。ジョブが `COMPLETED`、一般・管理 API の内部監視が両方とも HTTP 200・`UP` なら成功。待機がタイムアウトした場合は ECS → クラスター → タスクで同じ ARN を確認し、二重起動しない。
6. Track も確認する場合は書込みを承認した試験環境で架空データを 1 件用意する。手順 1 の出力で `JOB_NAME=healthInfoMigrateBatchJob` に替え、`command` 配列の `"run.id=%s"` の後に `,"d=YYYYMMDD"` を追加する。日付は試験データの日に置き換える。実行後に [内部疎通](REFERENCE.md#cloud-map-の内部疎通)で対象件数・署名・保存結果を確認する。その他のジョブは [ジョブ名一覧](REFERENCE.md#ha-batch起動)から選ぶ。

### 証明書を発行する

1. `edit_dev` で以下を変更する。`public_zone_id` はゾーン ID、`environment_domain` は小文字で環境名を含め、最後にドットを付けない。既存証明書を使う場合だけ [対応する ARN](README.md#設定と事前確認) を指定する。

```hcl
public_zone_id             = "<公開ホストゾーンID>"
environment_domain         = "dev.example.com"
enable_public_certificates = true
root_front_url             = ""
health_info_dashboard_url  = ""
```

2. 保存して `update_dev`。既存ゾーンの作り直しがないことを確認する。発行が終わったら次を実行する。

```bash
terraform output public_fqdns
aws acm describe-certificate --region ap-northeast-1 \
  --certificate-arn "$(terraform output -raw alb_certificate_arn)" \
  --query 'Certificate.[Status,NotAfter,SubjectAlternativeNames]' --output json
aws acm describe-certificate --region us-east-1 \
  --certificate-arn "$(terraform output -raw cloudfront_certificate_arn)" \
  --query 'Certificate.[Status,NotAfter,SubjectAlternativeNames]' --output json
```

3. 東京は `dashboard`・`root-api`・`api`、[米国東部（バージニア北部）](https://docs.aws.amazon.com/AmazonCloudFront/latest/DeveloperGuide/cnames-and-https-requirements.html)は `root` が証明書の対象で、両方 `ISSUED`、有効期限内であることを確認する。発行待ちが続く場合は Route 53 の NS・検証 CNAME、ACM の検証状態を確認する。検証 CNAME は消さない。
4. ECS の 4 サービスが再び安定したことを確認する。管理 API の `FRONT_URL` が `https://root.dev.example.com`、Dashboard の `HEALTHINFO_DASHBOARD_URL` が `https://dashboard.dev.example.com/` になっていることを確認する。

### ALB を作る

1. 対象版の Dashboard で `GET /healthz` が本文なしの 200 を返すことを [配布前のテスト](../../ha-dashboard/src/test/java/jp/co/ha/dashboard/config/DashboardCsrfWebTest.java)と承認済みの内部確認手段で確認する。タスクの公開 IP への直接接続は許可しない。
2. 画面と API の動作確認に使う出口 IPv4 をネットワーク管理者と確認する。CloudShell の一時的な IP を許可リストに追加しない。
3. 以下は同じ許可元で画面と両 API を試す例。3 か所の `192.0.2.5` を承認済みの出口 IPv4 に置き換え、末尾に `/32` を付けて通常更新する。接続元を分ける場合は各 API の範囲を `alb_ingress_cidrs` 内に収める。`0.0.0.0/0` は使わない。

```hcl
enable_public_alb      = true
publish_alb_dns        = false
alb_ingress_cidrs      = ["192.0.2.5/32"]
root_api_allowed_cidrs = ["192.0.2.5/32"]
enable_public_api      = true
api_allowed_cidrs      = ["192.0.2.5/32"]
```

4. CloudShell で確認する。一般 API を外部から使わない場合だけ `enable_public_api = false`、`api_allowed_cidrs = []` とし、以降の一般 API の外部試験を省く。

```bash
terraform output -raw alb_dns_name
echo
terraform output target_group_arns
for arn in $(terraform output -json target_group_arns | jq -r '.[]'); do
  aws elbv2 describe-target-health --target-group-arn "$arn" \
    --query 'TargetHealthDescriptions[].[Target.Port,TargetHealth.State,TargetHealth.Reason]' --output table
done
```

5. Dashboard 80、管理 API 8082、一般 API 8081 で稼働中の全タスクが `healthy` になるまで待つ。対象が空・`unhealthy` なら DNS を公開しない。
6. 以下の ALB・API 宛ての `curl` は、承認済みの出口を使える CloudShell で実行する。例えば、既存の許可済み NAT を経由する [CloudShell VPC 環境](https://docs.aws.amazon.com/cloudshell/latest/userguide/using-cshell-in-vpc.html)を疎通確認に使える。Terraform の操作は標準の CloudShell に戻って行う。許可元から確認できない場合は許可範囲を広げず、DNS 公開を保留する。

`DOMAIN` は環境ドメイン、`ALB` は `alb_dns_name` のホスト名のみ。証明書の警告は無視しない。

```bash
DOMAIN=dev.example.com
ALB='<alb_dns_nameの値>'
curl -sS -o /dev/null -w '%{http_code}\n' --connect-to "dashboard.$DOMAIN:443:$ALB:443" "https://dashboard.$DOMAIN/login"
curl -sS -o /dev/null -w '%{http_code}\n' --connect-to "root-api.$DOMAIN:443:$ALB:443" "https://root-api.$DOMAIN/api/root/session"
curl -sS -o /dev/null -w '%{http_code}\n' --connect-to "api.$DOMAIN:443:$ALB:443" "https://api.$DOMAIN/actuator/health/liveness"
curl -sS -o /dev/null -w '%{http_code} %{redirect_url}\n' --connect-to "dashboard.$DOMAIN:80:$ALB:80" "http://dashboard.$DOMAIN/login"
```

上から `200`、`200`、`404`（外部からの監視パスを遮断）、`301` と正規 HTTPS のログイン URL を確認する。許可外の端末では接続できないことも確認する。DNS 公開前でも ALB 自体には到達できる。

### 管理画面の配布

1. 新規は次の設定で通常更新する。再配布だけなら、既存の公開設定を変えず 2 へ進む。管理画面の静的ファイルは正規ホスト名から公開される。管理 API の許可 IP 設定は静的ファイルには適用されない。

```hcl
enable_root_front      = true
publish_root_front_dns = false
root_front_url         = ""
```

2. CloudShell で次を実行する。値が空・`null` の場合は止める。

```bash
terraform output public_fqdns
for key in root_front_url root_front_bucket_name root_front_kms_key_arn root_front_distribution_id root_front_distribution_domain; do
  printf '%s = ' "$key"
  terraform output -raw "$key"
  echo
done
```

3. 東京の **CodeBuild → ビルドプロジェクト** で生成用と配布用を分ける。両方ともソース・成果物は CodePipeline、Linux、Node.js 24.2 以上の 24 系、特権モード OFF。配布用には AWS CLI v2 を用意する。
   - **IAM → ロール → 配布用のサービスロール** を開く。[配布専用ポリシー例](../cd/README.md#iam-の差分)の `BUCKET`、`KEY_ARN`、`DISTRIBUTION` は直前の出力、`ACCOUNT` は手順 2 のアカウント ID に替える。管理者が承認した内容を配布用ロールだけに設定する。
   - 生成用に配布権限を付けない。Pipeline ロールで対象 2 プロジェクトの `codebuild:StartBuild` と `codebuild:BatchGetBuilds` を確認する。

| プロジェクト | ビルド仕様 |
| --- | --- |
| 生成用 | `ha-infra/cd/buildspec-ha-root-front-cd-dev.yml` |
| 配布用 | `ha-infra/cd/buildspec-ha-root-front-deploy-dev.yml` |

4. 各プロジェクトの **編集 → 環境 → 環境変数** を開く。ドメインを置き換え、URL 末尾の `/` の有無を表に合わせる。

| 設定先 | 名前 | 値 |
| --- | --- | --- |
| 両方 | `API_BASE_URL` | `https://root-api.dev.example.com/api/root/` |
| 両方 | `ROOT_FRONT_URL` | `root_front_url` の値。例 `https://root.dev.example.com` |
| 配布用のみ | `ROOT_FRONT_BUCKET_NAME` | `root_front_bucket_name` の値 |
| 配布用のみ | `ROOT_FRONT_KMS_KEY_ARN` | `root_front_kms_key_arn` の値 |
| 配布用のみ | `ROOT_FRONT_DISTRIBUTION_ID` | `root_front_distribution_id` の値 |

5. **CodePipeline → 管理画面のパイプライン → 編集**。新規なら手順 5 と同様に作成する。旧 S3 配布アクションを止め、次の順で別ステージにする。

| ステージ | 選択する項目 | 入力 → 出力 |
| --- | --- | --- |
| Source | 承認済みのリポジトリ・ブランチ | 対象コミット → `Source` |
| Build | CodeBuild の生成用プロジェクト | `Source` → `FrontSite` |
| Deploy | CodeBuild の配布用プロジェクト。[プライマリソース](https://docs.aws.amazon.com/codepipeline/latest/userguide/action-reference-CodeBuild.html)を `Source` に指定 | `Source` と `FrontSite` → 出力なし |

6. Deploy **アクション**の環境変数に `FRONT_RELEASE_ID` を追加し、値に `#{codepipeline.PipelineExecutionId}` をそのまま入れる。保存して「変更のリリース」。生成・配布の成功、CloudFront → ディストリビューションで `Deployed`、無効化で `Completed` を確認する。
7. CloudShell で次を実行する。`CF` は `root_front_distribution_domain` の値。`BUCKET` は管理画面専用の `root_front_bucket_name` の値。

```bash
DOMAIN=dev.example.com
CF='<配信用ドメイン>'
BUCKET='<管理画面専用バケット名>'
curl -sS -o /dev/null -w '%{http_code}\n' --connect-to "root.$DOMAIN:443:$CF:443" "https://root.$DOMAIN/login"
curl -sS -o /dev/null -w '%{http_code}\n' "https://$CF/login"
curl -sS -o /dev/null -w '%{http_code}\n' "https://$BUCKET.s3.ap-northeast-1.amazonaws.com/index.html"
```

上から `200`、`403`、`403` を確認する。正規 URL 以外で HTML を取得できたら中止する。

### DNS の公開と動作確認

1. CloudShell で `publish_alb_dns = true` **だけ**を通常更新する。Route 53 → ホストゾーンで `dashboard`、`root-api`、公開する場合は `api` の A レコードが今回の ALB を指すことを確認する。
2. 許可元の CloudShell で次を実行する。名前解決に失敗したら反映を待つ。両方とも `200` になってから進む。

```bash
DOMAIN=dev.example.com
curl -sS -o /dev/null -w '%{http_code}\n' "https://dashboard.$DOMAIN/login"
curl -sS -o /dev/null -w '%{http_code}\n' "https://root-api.$DOMAIN/api/root/session"
```

3. CloudShell で `publish_root_front_dns = true` を別に通常更新する。Route 53 で `root` の A・AAAA が CloudFront を指すことを確認する。次を実行する。

```bash
terraform output public_endpoints
```

4. 表のドメインを出力に合わせる。初回は Dashboard のログイン画面から試験用メールアドレスで新規登録し、本人確認を済ませる。管理画面には別途用意した検証用管理者を使う。実データを入力しない。

| 対象 | 操作 | 成功の目印 |
| --- | --- | --- |
| Dashboard | `https://dashboard.dev.example.com/login` でログイン。試験用データを登録・再表示してログアウト | 証明書警告なし。計算結果を表示できる |
| 管理画面 | `https://root.dev.example.com/login` でログイン。画面移動・再読込・ログアウト | ログイン中の再読込で状態を保持。ログアウト後は保護画面に戻れない |
| 管理 API | ブラウザーの開発者ツール → ネットワークで `https://root-api.dev.example.com/api/root/session` を確認 | 200。CORS・混在コンテンツのエラーなし。未認証時は管理権限なし |
| 一般 API | 公開した場合のみ、下の [一般 API の照会](#一般-api-の照会)を実行 | 本人の試験データを取得。キーなしでは取得不可 |
| Track・Batch | [Batch の起動](#batch-の起動)で確認 | 内部 HTTP で疎通。Track の公開 DNS と Batch の公開 URL はない |

5. [AWS 実機確認票 A1〜B7](../../ha-docs/content/04_plans/1293/aws-checks.md)の該当行に沿って許可外アクセス・Cookie・認証・失効・内部経路も確認する。秘密値や応答本文を記録しない。失敗時は下の復旧手順へ進む。
6. 旧サイトがある場合は所有者と旧 Website、匿名読取、公開 ACL、旧 DNS を閉鎖する。旧データは残す。旧経路の拒否を確認後に通知と自動配布を戻す。CloudShell の最新 `terraform.tfvars`、送信先 JSON、`backend.hcl`、ロックファイルを手元の安全な場所に保存する。古い ZIP で上書きしない。

### 一般 API の照会

1. [Dashboard](../../ha-dashboard/README.md) に検証用の一般利用者でログインする。ユーザ設定 → 健康情報 API キーの管理を開き、本人確認して試験用のキーを発行する。表示は 1 回だけ。既存キーを使っている場合は再発行しない。
2. 許可元の CloudShell で次の枠を実行する。ドメインを自分の環境に替える。本人の試験用利用者 ID と登録済みの健康情報 ID を使う。キーは入力欄にだけ貼り付ける。

```bash
(
  set +x
  DOMAIN=dev.example.com
  if [ "$DOMAIN" = dev.example.com ]; then echo '実際の環境ドメインに変更してください'; exit 1; fi
  printf '送信先 https://api.%s\n' "$DOMAIN"
  read -r -p "利用者 ID: " USER_ID
  read -r -p "健康情報 ID: " INFO_ID
  read -rs -p "試験用 API キー: " API_KEY
  echo
  URL="https://api.$DOMAIN/api/$USER_ID/healthinfo/$INFO_ID"
  printf 'Api-Key: %s\n' "$API_KEY" | curl -q -sS -H @- -o /dev/null -w '%{http_code}\n' "$URL"
  curl -q -sS -o /dev/null -w '%{http_code}\n' "$URL"
)
```

3. 1 回目は `200`、2 回目は [API 仕様](../../ha-docs/content/03_design/02_api/openapi.yaml)の `400` を確認する。試験専用に発行したキーは確認後に失効させる。[DNS の公開と動作確認](#dns-の公開と動作確認)の 5 に戻る。

### ALB の停止と再開

**停止**　希望数 0 だけでは ALB の課金が続く。環境全体の削除は行わない。

1. 通知・外部処理・自動配布を止め、実行中の Batch が終わるまで待つ。
2. `publish_alb_dns = false` だけを通常更新する。Route 53 で ALB の A レコードが消え、旧 DNS のキャッシュ期限が過ぎ、処理中の通信が終わるまで待つ。
3. `enable_public_alb = false` を別に通常更新する。削除は ALB 関連だけ。ECS の関連付け解除を確認し、台数、タグ、Cloud Map、DB、証明書と検証 CNAME、管理画面の S3・鍵・CloudFront を残す。`enable_root_front` は変更しない。
4. `terraform output public_alb_enabled` が `false`、`terraform output target_group_arns` が空であることを確認する。管理画面の表示は残るが、管理 API とログインは利用できない。ECS、RDS、保管などの [残る料金](../../ha-docs/content/04_plans/1293/cost.md) を確認する。

**再開**　ACM で 2 枚の発行状態・有効期限・更新適格性と検証 CNAME を確認する。失効・期限切れなら再発行と検証を先に行う。稼働数を確認し、`publish_alb_dns = false` のまま `enable_public_alb = true` を通常更新する。[ALB を作る](#alb-を作る)の 4 以降を**新しい ALB 名**で実行する。正常なら `publish_alb_dns = true` を通常更新し、正規 URL で再ログインしてから通知・自動配布を再開する。

### 失敗時の復旧

後続の配布・通知を止める。DNS 公開前なら公開しない。公開後は対象の入口を停止する。[タスクと画面の復旧手順](../cd/README.md#失敗時の再実行と復旧)で復旧先を確認し、常駐 4 サービスと管理画面は CodePipeline で再配布する。基盤設定と Batch のタグは、配布と重ならないように CloudShell の Terraform で戻す。復旧先の HTTPS が確認できない間は停止を継続する。タスクへの直接 HTTP と S3 の匿名公開は有効にしない。

## 8. 削除

**データを含む環境全体の廃棄に明示的な承認を得た場合のみ実行する。** ALB 停止時、または証明書・検証 CNAME・配信先・鍵・データ等を保持する場合は実行しない。 [廃棄条件](README.md#削除する場合)を確認する。

1. 手順 2 の実行後、AWS アカウント・東京リージョン・dev の `backend.hcl` を確認する。
2. CD・Batch・S3 への書き込みを止め、実行中のジョブと分析の終了を待つ。
3. 管理画面用バケットは自動で空にならない。S3 → 対象バケット → オブジェクト → バージョンを表示し、過去版・削除マーカーを含むデータがあれば中止する。共用 S3 でもバージョニングを使った場合は同じ確認を行う。
4. **RDS・DynamoDB・ECR・共用 S3・ログ・キューを破棄してよいことを確認する。**

```bash
export TF_DATA_DIR=/tmp/work/application
terraform -chdir="$APP_TF_DIR" state show module.application.aws_s3_bucket.app_data | grep force_destroy
BUCKET=$(terraform -chdir="$APP_TF_DIR" output -raw app_data_bucket_name)
OWNER=$(aws sts get-caller-identity --query Account --output text)
aws s3api list-objects-v2 --bucket "$BUCKET" --expected-bucket-owner "$OWNER" \
  --max-keys 1 --no-paginate --query KeyCount --output text
```

確認失敗時、または `force_destroy = false` で件数が `1` の場合は中止する。共用 S3 全件の削除を別途承認された場合は[通常更新](#通常更新)で `allow_dev_bucket_cleanup = true` を反映し、再確認する。

**分析基盤がある場合のみ先に削除する。** 以下の各操作では `plan -destroy` と `destroy` の削除対象を両方確認し、廃棄を承認された対象だけなら `yes` を入力する。 `state list` が空になるまでアプリ基盤の削除に進まない。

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

`terraform state list` の出力が空であること、RDS・ECS タスク・踏み台・EBS・パブリック IPv4・共用 S3 の削除、KMS キーの削除予約を確認する。
