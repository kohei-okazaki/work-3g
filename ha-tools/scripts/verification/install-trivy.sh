#!/usr/bin/env bash
# CodeBuild と GitHub Actions の Linux x86_64 用。標準出力には配置先だけを返す。
set -euo pipefail
[[ $(uname -sm) == "Linux x86_64" ]]
version=0.77.0
checksum=c9504e6ff8184b91e8e7266c84ad8538f76347f1e5488e07cb083855883cd9a6
dir=$(mktemp -d)
curl -fsSL --connect-timeout 20 --max-time 600 --retry 2 \
  "https://github.com/aquasecurity/trivy/releases/download/v$version/trivy_${version}_Linux-64bit.tar.gz" -o "$dir/trivy.tar.gz"
echo "$checksum  $dir/trivy.tar.gz" | sha256sum --check --status
tar -xzf "$dir/trivy.tar.gz" -C "$dir" trivy
echo "$dir"
