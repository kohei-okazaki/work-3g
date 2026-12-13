#!/usr/bin/env bash
# 各検証の入口から source する。呼び出し元の作業ディレクトリに依存しない。
set -euo pipefail
scripts=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)
cd "$scripts/../../.."
root=$PWD
verbose=false
if [[ ${1:-} == --verbose ]]; then
  verbose=true
  shift
fi

usage() {
  echo "Usage: bash ${0##*/} [--verbose] $1" >&2
  exit 2
}

# 標準出力・標準エラーにはテストデータが含まれ得る。保存前に診断情報を抽出する。
run() {
  local step=$1 log status code=0
  shift
  mkdir -p "$root/target/verification"
  log=$(mktemp "$root/target/verification/$step.XXXXXX")
  if $verbose; then echo "RUN $step (${log#"$root/"})"; fi
  if ! "$@" 2>&1 | LC_ALL=C awk -f "$scripts/diagnostics.awk" > "$log"; then
    status=("${PIPESTATUS[@]}")
    code=${status[0]}
    if (( status[1] )); then
      echo "Failed to record diagnostics ($step)" >&2
      if (( !code )); then code=${status[1]}; fi
    fi
  fi
  if $verbose; then
    cat "$log"
  elif (( code )); then
    tail -n 15 "$log" >&2
  else
    sed -n '/^summary /p' "$log"
  fi
  if (( code )); then
    echo "FAIL $step (exit $code) ${log#"$root/"}" >&2
    return "$code"
  fi
  echo "PASS $step"
}
