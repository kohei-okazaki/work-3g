#!/usr/bin/env bash

set -euo pipefail

TARGET="${1:?Specify the Terraform root module}"

if [[ ! -d "$TARGET" ]]; then
  echo "Directory not found: $TARGET" >&2
  exit 1
fi

cd "$TARGET"

echo "=== Terraform version ==="
terraform version

echo "=== Format check ==="
if [[ ${2:-} == --isolated ]]; then
  # 呼び出し元が用意した一時コピーで子モジュールも検査する。
  terraform fmt -check -recursive ../..
  echo "=== Initialization ==="
  terraform init -backend=false -input=false -no-color
else
  terraform fmt -check -recursive
fi

echo "=== Validation ==="
terraform validate -no-color

if [[ -f .tflint.hcl ]]; then
    echo "=== TFLint ==="
    tflint
fi

echo "=== Validation completed ==="
