# dev 環境の操作手順

## 1. 事前準備

- 開発端末の更新だけなら [ローカルでの再初期化と検証](README.md#反映前のチェック) までで完了。以下は AWS 環境を操作するときの手順。

- [公開設定の検査結果と配布保留の解除](../../ha-docs/content/04_plans/1293/security.md#機械検査とリリース条件)を確認 → 作業承認後に開始。
- [AWS](https://console.aws.amazon.com/) にサインイン → dev のアカウント → **東京（ap-northeast-1）** を選択。
- Web アプリの ECS 再配布だけなら [5. アプリ配布](#5-アプリ配布codepipeline) へ。
- 初回は [S3・パラメータストアの準備](README.md#事前準備初回のみ) を完了。
- **初回・terraformファイル修正時**、パソコンで `ha-infra\terraform` を開き、使う基盤の `terraform.tfvars` に dev 用の値を保存する。
  - **アプリ基盤**　`01_applications\environments\dev\terraform.tfvars`
  - **分析基盤を使う場合のみ**　`02_analytics\environments\dev\terraform.tfvars` に `slack_team_id` と `slack_channel_id` を設定する。
- **初回のみ**、**Systems Manager → パラメータストア → `/ha-project-dev/db/master/password` → 概要** の「バージョン」と、アプリ基盤の `db_master_password_parameter_version` を照合。違う場合だけ数字を直して保存する。パスワードは入力しない。
- **terraformファイル修正時**、前回 CloudShell で変更した `image_tag`、`*_desired_count`、公開設定のうち、引き継ぐ値をパソコンのアプリ基盤の `terraform.tfvars` に反映する。
- `ha-infra` に戻る → `terraform` フォルダを右クリック → **圧縮先 → ZIP ファイル**。
- `terraform.zip` を開く → `terraform` 直下に `01_applications` と `02_analytics` があり、使う基盤の `environments\dev` に設定済みの `terraform.tfvars` が入っていることを確認する。
- その他の `*.tfvars`、`*.tfvars.json`、`*.tfstate*`、`*.tfplan`、`.env`、`.terraform`、古い `*.zip` は ZIP から除外する。

## 2. CloudShell の準備

- AWS 画面上部の **CloudShell** を開く → 起動するたびに次のブロック全体を貼り付けて `Enter`。

```bash
export AWS_REGION=ap-northeast-1 AWS_DEFAULT_REGION=ap-northeast-1 AWS_PAGER=""
export TF_WORKSPACE=default TF_PLUGIN_CACHE_DIR=/tmp/work/plugin-cache
export TF_DATA_DIR=/tmp/work/application
APP_TF_DIR="$HOME/terraform/01_applications/environments/dev"
ANALYTICS_TF_DIR="$HOME/terraform/02_analytics/environments/dev"
mkdir -p "$TF_PLUGIN_CACHE_DIR" &&
sudo dnf install -y unzip nano jq dnf-plugins-core shadow-utils &&
sudo dnf config-manager --add-repo https://rpm.releases.hashicorp.com/AmazonLinux/hashicorp.repo &&
sudo dnf install -y terraform-1.17.3 &&
echo "インストール完了"
```

- `インストール完了` が表示され、入力待ち（`~ $`）に戻ったら、次の 1 行だけを貼り付けて `Enter`。

```bash
terraform version
```

- `インストール完了` が出ない場合や、`Terraform v1.17.3` が表示されない場合は、直前のエラーまたは表示されたバージョンを控えてインフラ担当者に連絡する。
- `Terraform v1.17.3` が表示されたら、今回の作業を選ぶ。
  - **初めて dev 環境を作る** → [ZIP のアップロードと展開](#zip-のアップロードと展開)へ。旧手順で展開済みなら、先に[前回の設定を退避](#前回の設定を退避)する。
  - **terraformファイル修正時** → [前回の設定を退避](#前回の設定を退避)へ。
  - **前回と同じファイルを使う** → [3. アプリ基盤の反映](#3-アプリ基盤の反映)へ。
  - **ZIP の更新中に再接続した** → 退避済みなら [ZIP のアップロードと展開](#zip-のアップロードと展開)、展開済みなら [展開後の手順](#展開後の手順)へ。

### 前回の設定を退避

- 前回の `terraform` フォルダと `terraform.zip` を退避する。次を実行 → `退避完了` の右に表示された `dev-backup.` で始まるフォルダ名を控える。

```bash
(
  set -e
  cd "$HOME"
  if [ ! -d terraform ]; then echo "退避する terraform フォルダがありません"; exit 1; fi
  backup=$(mktemp -d dev-backup.XXXXXXXX)
  mv terraform "$backup/"
  if [ -f terraform.zip ]; then mv terraform.zip "$backup/"; fi
  echo "退避完了 $backup"
)
```

### ZIP のアップロードと展開

- **アクション → ファイルのアップロード → ファイルを選択 → terraform.zip → アップロード**。
- 次を実行 → `展開完了` を確認。

```bash
(
  set -e
  cd "$HOME"
  if [ -e terraform ]; then echo "先に前回の設定を退避してください"; exit 1; fi
  unzip terraform.zip
  app=terraform/01_applications/environments/dev
  if [ ! -f "$app/main.tf" ] || [ ! -s "$app/terraform.tfvars" ]; then
    echo "手順 1 でアプリ基盤の terraform.tfvars を含めて ZIP を作り直してください"
    exit 1
  fi
  echo "展開完了"
)
```

### 展開後の手順

- **初めて dev 環境を作る** → 下の復元コマンドは実行せず、[新規作成時のみ](#新規作成時のみ)へ。
- **terraformファイル修正時のみ** → 次を実行 → 退避先の番号を入力 → `Enter`。両基盤の `terraform.tfvars` は ZIP のものをそのまま使う。
- 退避先が分からない場合は `0` → `Enter` で中止。`退避先なし` の場合は、退避時と同じ AWS アカウント・ユーザー・東京リージョンで CloudShell を開き直す。

```bash
(
  set -e
  cd "$HOME"
  shopt -s nullglob
  backups=(dev-backup.????????)
  if (( ${#backups[@]} == 0 )); then echo "退避先なし"; exit 1; fi
  PS3="退避先の番号（中止は 0）> "
  backup=""
  select backup in "${backups[@]}"; do break; done
  if [ -z "$backup" ]; then echo "復元中止"; exit 1; fi
  app=terraform/01_applications/environments/dev
  analytics=terraform/02_analytics/environments/dev
  if [ ! -f "$app/main.tf" ] || [ ! -s "$app/terraform.tfvars" ] || [ ! -f "$analytics/main.tf" ]; then
    echo "ZIP の展開を確認してください"
    exit 1
  fi
  egress="$app/https-egress.auto.tfvars.json"
  if [ ! -s "$backup/$egress" ]; then
    echo "退避先に https-egress.auto.tfvars.json がありません"
    exit 1
  fi
  if [ ! -e "$egress" ]; then cp "$backup/$egress" "$egress"; fi
  for dest in "$app" "$analytics"; do
    for file in backend.hcl .terraform.lock.hcl; do
      if [ -f "$backup/$dest/$file" ]; then cp "$backup/$dest/$file" "$dest/"; fi
    done
  done
  echo "復元完了"
)
```

- `復元完了` が表示されたら [3. アプリ基盤の反映](#3-アプリ基盤の反映)へ。

### 新規作成時のみ

- ZIP から展開した `terraform.tfvars` をそのまま使う。`https_egress_cidrs` の 3 項目は `[]`、`bastion_key_name` と `track_django_allowed_hosts` は `""` のまま。公開設定は[手順 9](#9-https-公開)まで変更しない。
- dev 用の **HTTPS 送信先** の一覧を用意する。手元にない場合はインフラ担当者に `ecs`・`java`・`bastion` ごとの[送信先一覧](README.md#https送信先の設定)を依頼する。
- `nano "$APP_TF_DIR/https-egress.auto.tfvars.json"` を実行 → 次を貼り付ける。

```json
{
  "https_egress_cidrs": {
    "ecs": ["<ECS の送信先>"],
    "java": [],
    "bastion": ["<踏み台の送信先>"]
  }
}
```

- `<ECS の送信先>` と `<踏み台の送信先>` を `< >` ごと一覧の値に置き換える。初回は両方とも 1 件以上入力する。
- `java` は追加の送信先がある場合だけ入力。複数件の記入例は `["192.0.2.0/28", "198.51.100.10/32"]`（例の IP は使わない）。
- `Ctrl+O` → `Enter` → `Ctrl+X` で保存して閉じる。

## 3. アプリ基盤の反映

- CodePipeline の自動配布を停止 → 実行中の配布と Batch の終了を待つ。
- CloudShell で `cd "$APP_TF_DIR" && cat backend.hcl` → 保存先のバケット名と `dev/application/terraform.tfstate` を確認。

```bash
terraform init -backend-config=backend.hcl && terraform workspace show
```

- `default` を確認 → 既存環境は[通常反映](#通常反映)へ。再接続時は作業中の手順に戻る。
- **新規作成・削除後の再作成のみ**、ECS の対象サービスが 0 件であることを確認。
- [新規作成用の設定](README.md#新規構築)で 4 つの `*_desired_count` がすべて `0` なら次へ。変更が必要な場合だけ `nano "$APP_TF_DIR/terraform.tfvars"` で `0` にして保存。
- 次を実行 → 追加のみで `0 to change, 0 to destroy` なら `yes` → `Enter`。

```bash
terraform plan  -var='bootstrap_ecs_services=true' -var='enable_bastion=true' &&
terraform apply -var='bootstrap_ecs_services=true' -var='enable_bastion=true'
```

- `Apply complete!` を確認 → 月次分析を使う場合は [4](#4-分析基盤の反映)、それ以外は [5](#5-アプリ配布codepipeline) へ。

### 通常反映

- **CloudShell で設定を変更する場合のみ**、`nano "$APP_TF_DIR/terraform.tfvars"` → 指定項目を変更 → `Ctrl+O` → `Enter` → `Ctrl+X`。
- 次を実行 → 予定した変更だけなら `yes`、それ以外は `no` → `Enter`。

```bash
cd "$APP_TF_DIR" && terraform plan && terraform apply
```

- `Apply complete!` または `No changes.` を確認。

## 4. 分析基盤の反映

- ZIP から展開した `02_analytics/environments/dev/terraform.tfvars` をそのまま使う。
- `cat "$ANALYTICS_TF_DIR/backend.hcl"` → `dev/analytics/terraform.tfstate` を確認。
- 次を実行 → 予定した変更だけなら `yes` → `Enter`。

```bash
(
  set -e
  if [ ! -s "$ANALYTICS_TF_DIR/terraform.tfvars" ]; then
    echo "手順 1 で分析基盤の terraform.tfvars を含めて ZIP を作り直してください"
    exit 1
  fi
  terraform -chdir="$APP_TF_DIR" output -json analytics_inputs > /tmp/work/application-inputs.json
  mv /tmp/work/application-inputs.json "$ANALYTICS_TF_DIR/application.auto.tfvars.json"
  export TF_DATA_DIR=/tmp/work/analytics
  cd "$ANALYTICS_TF_DIR"
  terraform init -backend-config=backend.hcl
  terraform plan && terraform apply
)
```

## 5. アプリ配布（CodePipeline）

- 初回・再作成時は [ha-infra/cd](../cd/README.md) の設定と [ECR・ECS の配布先](README.md#5-1-コンテナイメージをecrへ登録する)を確認。
- [CodePipeline](https://console.aws.amazon.com/codesuite/codepipeline/home?region=ap-northeast-1) → **パイプライン** → 対象名を選択。
- 初回は **一般 API → 管理 API → Track → Dashboard → Batch** の順に 1 件ずつ選択。再配布時は対象だけ選択。
- 対象の版を確認 → **変更のリリース** → **履歴の表示** → 今回の実行 ID → 緑色の **Succeeded** を確認。
- CloudShell が時間切れになったら **履歴の表示** から同じ実行 ID を開く。配布完了後は [2](#2-cloudshell-の準備) → [3](#3-アプリ基盤の反映) の初期化だけ再実行。
- **タイムライン → Build → アーティファクト → Image** をダウンロード → `image-uri.txt` の `dev-` から始まるタグを控える。
- Web アプリは **ECS → クラスター → 対象のクラスター → サービス → 対象名 → タスク定義** でタグを照合。再配布のみならここで終了。
- Batch の再配布時は `image_tag` だけを変更して[通常反映](#通常反映)。

## 6. DB 初期設定（新しい DB のみ）

- CloudShell のターミナル 1 で[接続コマンド](README.md#ターミナル1接続用トンネルを開く)を実行 → `Waiting for connections` を確認。
- **＋** でターミナル 2 を開く → [MySQL 接続・DB とユーザーの作成](README.md#ターミナル2mysqlに接続して初期設定する)を順番に実行。
- `app_user` で `work3g` に接続 → `exit` → ターミナル 1 に戻って `Ctrl+C`。

## 7. アプリ起動

- `image_tag` の引用符内に手順 5 の Batch タグを貼り付け、`enable_bastion = false`、`dashboard_desired_count = 1` に変更して[通常反映](#通常反映)。
- **CloudWatch → ロググループ → `/ecs/ha-project-dev/ha-dashboard` → 最新のログ** で `Started Application` を確認。
- `api_desired_count`、`root_api_desired_count`、`track_desired_count` をすべて `1` に変更して[通常反映](#通常反映)。
- **ECS → クラスター → 対象のクラスター → サービス** で 4 件とも実行中のタスクが 1 件になるまで待つ。

## 8. Batch 実行（必要時のみ）

- 試験用の通知先を確認 → CloudShell で `terraform output -raw batch_run_command` を実行。
- 出力された `JOB_NAME=healthCheckBatchJob` から行末までをコピー → 同じ CloudShell に 1 回だけ貼り付けて `Enter`。
- **ECS → クラスター → タスク** → 出力された `taskArn` のタスクを開く → `STOPPED`、終了コード `0` を確認。

## 9. HTTPS 公開

- 設定を変更するたびに CloudShell で `nano "$APP_TF_DIR/terraform.tfvars"` を実行。保存は `Ctrl+O` → `Enter` → `Ctrl+X`。

### 証明書を準備する

- dev 用のドメイン名と公開ホストゾーン名を用意する。不明な場合はインフラ担当者に確認する。
- **Route 53 → ホストゾーン** → 指定された名前でタイプが **パブリック** の行から、`Z` で始まるホストゾーン ID をコピー。
- `terraform.tfvars` を開き、`public_zone_id` の `""` の中にコピーした ID を貼り付ける。
- `environment_domain` の `""` の中に dev 用のドメイン名だけを小文字で入力（記入例 `dev.example.com`）。`https://` や末尾の `/` は付けない。
- 証明書を新規発行する場合は `existing_alb_certificate_arn` と `existing_cloudfront_certificate_arn` を `""` のままにする。
- [既存の証明書](README.md#設定と事前確認)を使う場合だけ **Certificate Manager → 証明書の一覧 → 対象の証明書** から ARN をコピー。東京は `existing_alb_certificate_arn`、米国東部（バージニア北部）は `existing_cloudfront_certificate_arn` に貼り付ける。
- `root_front_url` と `health_info_dashboard_url` は `""` のままにする。
- `enable_public_certificates = true` に変更 → 保存 → [通常反映](#通常反映)。
- **Certificate Manager → 証明書の一覧** → 東京と米国東部（バージニア北部）で対象の証明書が両方とも **発行済み** になったら、リージョンを東京に戻す。

### 接続を許可する端末を設定する

- 手順 2 の送信先とは別に、dev の検証用に許可された **接続元** の一覧を用意する。手元にない場合はインフラ担当者に下記の項目名ごとに依頼する。
- `terraform.tfvars` を開き、次の 6 行を書き換える。`< >` の部分を一覧の値に置き換える（1 件の記入例 `["192.0.2.5/32"]`）。

```hcl
enable_public_alb      = true
publish_alb_dns        = false
alb_ingress_cidrs      = ["<Dashboard と各 API への接続を許可する範囲>"]
root_api_allowed_cidrs = ["<管理画面にログインする端末の接続元>"]
enable_public_api      = false
api_allowed_cidrs      = []
```

- 一般 API を公開する場合だけ `enable_public_api = true` に変更し、`api_allowed_cidrs` に一般 API の接続元を入力する。
- `alb_ingress_cidrs` に各 API の接続元も含める → 保存 → [通常反映](#通常反映)。
- **EC2 → ターゲットグループ → 対象グループ → ターゲット** で公開するサービスがすべて `healthy` になったことを確認。

### 管理画面を配布して公開する

- `enable_root_front = true`、`publish_root_front_dns = false` に変更 → 保存 → [通常反映](#通常反映)。
- **CodeBuild → ビルドプロジェクト → 対象のプロジェクト → ビルドの詳細 → 環境 → 編集** で、管理画面の[環境変数](../cd/README.md#環境変数)を開く。
- **生成用と配布用の両方** に次の 2 項目を設定する。
  - `ROOT_FRONT_URL` に直前の `Outputs` の `root_front_url` を貼り付ける。
  - `API_BASE_URL` に `https://root-api.<環境ドメイン>/api/root/` を入力し、`<環境ドメイン>` を `environment_domain` の値に置き換える。
- **配布用のみ**、直前の `Outputs` から次の値も貼り付ける。
  - `root_front_bucket_name` → `ROOT_FRONT_BUCKET_NAME`
  - `root_front_kms_key_arn` → `ROOT_FRONT_KMS_KEY_ARN`
  - `root_front_distribution_id` → `ROOT_FRONT_DISTRIBUTION_ID`
- 各プロジェクトで **設定の更新** を選択。
- **CodePipeline → 管理画面のパイプライン → 変更のリリース** → `Succeeded` を確認。
- [公開前の確認](README.md#公開前の確認と切替)を実施 → `publish_alb_dns = true` に変更 → 保存 → [通常反映](#通常反映)。
- `Apply complete!` を確認 → `publish_root_front_dns = true` に変更 → 保存 → [通常反映](#通常反映)。
- `terraform output public_endpoints` → Dashboard と管理画面の URL を開く → 試験用アカウントでログイン。
- [動作確認](../../ha-docs/content/04_plans/1293/aws-checks.md)の完了後に通知・自動配布を再開。

## 10. 一時停止・再開・削除

- **一時停止** → 通知・自動配布を停止 → `publish_alb_dns = false` で[通常反映](#通常反映) → [通信の終了を確認](README.md#停止と再開) → `enable_public_alb = false` で通常反映。
- **再開** → `enable_public_alb = true` で通常反映 → 全対象の `healthy` を確認 → `publish_alb_dns = true` で通常反映 → ログインを確認。
- **データを含む全削除を承認された場合のみ** → [削除前の確認](README.md#終了前の確認) → [月次分析を削除](README.md#分析基盤を作成した場合のみ先に削除する)（作成時のみ）→ [アプリ環境を削除](README.md#アプリ基盤を削除する)。
