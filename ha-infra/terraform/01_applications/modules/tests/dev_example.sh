#!/usr/bin/env bash
# リポジトリルートから実行する。dev の配線と公開手順を、設定例と AWS モックだけで確認する。
set -euo pipefail
unset TF_DATA_DIR TF_WORKSPACE TF_CLI_ARGS TF_CLI_ARGS_init TF_CLI_ARGS_test TF_LOG TF_LOG_PATH
export AWS_EC2_METADATA_DISABLED=true
src=ha-infra/terraform/01_applications
work=$(mktemp -d)
trap 'rm -rf -- "$work"' EXIT
app="$work/environments/dev"
mkdir -p "$work/modules" "$app/tests"
cp "$src"/modules/*.tf "$work/modules/"
cp "$src"/environments/dev/*.tf "$app/"
cp "$src/environments/dev/terraform.tfvars.example" "$app/terraform.tfvars"
terraform fmt -check "$app/terraform.tfvars"
# モジュール試験のプロバイダー定義と上書きだけを使う。既存の run は取り込まない。
mock="$app/tests/example.tftest.hcl"
sed '/^variables {/,$d; s/target = aws_/target = module.application.aws_/' \
  "$src/modules/tests/public_alb.tftest.hcl" > "$mock"
test "$(grep -c '^mock_provider "aws"' "$mock")" = 2
grep -q 'alias *= "us_east_1"' "$mock"
if grep -q '^run ' "$mock"; then exit 1; fi

cat >> "$mock" <<'HCL'
variables {
  https_egress_cidrs = { ecs = ["192.0.2.0/28"], java = [], bastion = ["192.0.2.0/28"] }
}
run "new_private" {
  command = plan
  variables {
    bootstrap_ecs_services = true
    enable_bastion = true
  }
  assert {
    condition = (
      output.resource_prefix == "ha-project-dev" &&
      length(output.batch_schedules) == 8 && alltrue([for job in output.batch_schedules : !job.enabled]) &&
      output.batch_schedules.ai_health_weekly.schedule_expression == "cron(0 6 ? * MON *)" &&
      output.batch_schedules.ai_health_monthly.schedule_expression == "cron(0 7 1 * ? *)" &&
      !output.public_alb_enabled && length(output.public_endpoints) == 0 &&
      length(output.public_fqdns) == 0 && length(output.target_group_arns) == 0 &&
      output.dashboard_desired_count == 0 && output.api_desired_count == 0 &&
      output.root_api_desired_count == 0 && output.track_desired_count == 0
    )
    error_message = "初回の非公開設定と希望数を確認してください。"
  }
}
HCL

# 各行は独立した plan。差分検査は同一のモック状態を使う alb_switch.mjs が担当する。
# 名前 / ALB / 画面 / 一般 API / ALB DNS / 画面 DNS / TG 数 / 公開 URL 数
while read -r name alb front api dns site targets urls; do
  echo "run \"$name\" {"
  echo '  command = plan'
  echo '  variables {'
  grep -E '^# (public_zone_id|environment_domain|enable_public_certificates|alb_ingress_cidrs|root_api_allowed_cidrs) ' \
    "$app/terraform.tfvars" | sed 's/^# /    /'
  if [ "$alb" = true ]; then
    grep -E '^# enable_public_alb ' "$app/terraform.tfvars" | sed 's/^# /    /'
  fi
  if [ "$api" = true ]; then
    grep -E '^# (enable_public_api|api_allowed_cidrs) ' "$app/terraform.tfvars" | sed 's/^# /    /'
  fi
  cat <<HCL
    enable_root_front = $front
    publish_alb_dns = $dns
    publish_root_front_dns = $site
    dashboard_desired_count = 1
    api_desired_count = 1
    root_api_desired_count = 1
    track_desired_count = 1
  }
  assert {
    condition = (
      output.public_alb_enabled == $alb && length(output.target_group_arns) == $targets &&
      length(output.public_endpoints) == $urls && output.dashboard_desired_count == 1 &&
      output.api_desired_count == 1 && output.root_api_desired_count == 1 && output.track_desired_count == 1 &&
      output.root_front_url == "https://root.dev.example.com" &&
      output.public_fqdns.root_api == "root-api.dev.example.com" &&
      (!$site || try(output.public_endpoints.root_front, "") == "https://root.dev.example.com") &&
      (!($api && $dns) || try(output.public_endpoints.api, "") == "https://api.dev.example.com/api/") &&
      (!$dns || try(output.public_endpoints.root_api, "") == "https://root-api.dev.example.com/api/root/")
    )
    error_message = "$name の出力を確認してください。"
  }
}
HCL
done >> "$mock" <<'CASES'
certificates false false false false false 0 0
before_dns   true  true  false false false 2 0
publish      true  true  false true  true  2 3
optional_api true  true  true  true  true  3 4
withdraw_dns true  true  true  false true  3 1
off          false true  true  false true  0 1
resume       true  true  true  false true  3 1
restore_dns  true  true  true  true  true  3 4
CASES
test "$(grep -c '^run ' "$mock")" = 9
terraform -chdir="$app" init -backend=false -input=false
# 一時コピーの試験はこの1ファイルのみ。Windows でのパス区切りの違いで
# -filter が一致せず、0 件で正常終了する場合も検出する。
terraform -chdir="$app" test -no-color | tee "$work/result.log"
grep -Fq 'Success! 9 passed, 0 failed.' "$work/result.log"
