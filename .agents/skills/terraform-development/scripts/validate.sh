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
terraform fmt -check -recursive

echo "=== Validation ==="
terraform validate -no-color

if command -v tflint >/dev/null 2>&1 &&
  [[ -f .tflint.hcl ]]; then
    echo "=== TFLint ==="
    tflint
fi

echo "=== Validation completed ==="
