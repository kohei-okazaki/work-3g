#!/usr/bin/env bash
# pip-audit はテスト用環境から分離し、監査対象は各 requirements から解決する。
set -euo pipefail
[[ $# == 1 ]] || { echo "Usage: audit-python.sh python | tools | --all" >&2; exit 2; }
case "$1" in
  python|tools) groups=("$1") ;;
  --all) groups=(python tools) ;;
  *) echo "Usage: audit-python.sh python | tools | --all" >&2; exit 2 ;;
esac
venv=$(mktemp -d /tmp/work3g-audit.XXXXXXXX)
trap '[[ $venv == /tmp/work3g-audit.???????? ]] && rm -rf -- "$venv"' EXIT
python3 -m venv "$venv"
"$venv/bin/python" -m pip install --quiet --only-binary=:all: pip-audit==2.10.1
status=0
for group in "${groups[@]}"; do
  code=0
  PIP_ONLY_BINARY=:all: "$venv/bin/python" "$(dirname "$0")/security.py" "$group" || code=$?
  if (( code > status )); then status=$code; fi
done
exit "$status"
