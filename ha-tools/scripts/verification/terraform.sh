#!/usr/bin/env bash
source "$(dirname "$0")/common.sh"
[[ $# == 1 ]] || usage '01_applications | 02_analytics | --all'
case $1 in
  --all) stacks=(01_applications 02_analytics) ;;
  01_applications|02_analytics) stacks=("$1") ;;
  *) usage '01_applications | 02_analytics | --all' ;;
esac

# 既存のバックエンド、ロック、tfvars、state を検証用ディレクトリに持ち込まない。
unset TF_DATA_DIR TF_CLI_ARGS TF_CLI_ARGS_init TF_CLI_ARGS_fmt TF_CLI_ARGS_validate TF_LOG TF_LOG_PATH
export CHECKPOINT_DISABLE=1
mkdir -p target/verification
work=$(mktemp -d "$root/target/verification/terraform.XXXXXXXX")
trap '[[ $work == "$root"/target/verification/terraform.???????? ]] && rm -rf -- "$work"' EXIT
for stack in "${stacks[@]}"; do
  verification_start "$stack"
  for dir in modules environments/dev; do
    src=ha-infra/terraform/$stack/$dir
    dest=$work/$stack/$dir
    mkdir -p "$dest"
    cp "$src"/*.tf "$dest/"
    cp ha-infra/terraform/.tflint.hcl "$dest/"
  done
  run "$stack" bash "$root/.agents/skills/terraform-development/scripts/validate.sh" \
    "$work/$stack/environments/dev" --isolated
  # 呼び出し先では未使用の宣言などを検出しないルールもあるため、子モジュールを直接検査する。
  run "$stack-modules" tflint --chdir="$work/$stack/modules"
  verification_finish 0
done
