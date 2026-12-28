#!/bin/bash

# ----------------------------------------------------------------------------------------
# 全バッチで共通的に処理するシェルスクリプト
# ----------------------------------------------------------------------------------------
set -eu

# read const.txt
COMMON_SCRIPT_DIR=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)
. "${COMMON_SCRIPT_DIR}/const.txt"

create_run_id() {
  date "+%Y%m%d%H%M%S%N-$$"
}

# 不正な日付で先行ジョブだけが動くことを防ぐ。
require_target_date() {
  if [[ $# != 1 || ! $1 =~ ^[1-9][0-9]{7}$ ]] || ! date -d "$1" +%Y%m%d >/dev/null 2>&1; then
    echo "usage: $0 YYYYMMDD" >&2
    exit 1
  fi
}

check_result() {
  if (( $2 != 0 )); then
    echo "[ERROR] $1 failed with exit code $2" >&2
    exit "$2"
  fi
}
