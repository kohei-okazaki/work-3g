#!/bin/bash

# ----------------------------------------------------------------------------------------
# 日次健康情報データ分析連携バッチ
# 
# 概要：指定した年月日の健康情報をCSVファイルに出力し圧縮してS3へ転送する。
#
# 引数：YYYYMMDD
# 
# input: MySQL.HEALTH_INFO
# 
# output: S3.analysis/YYYYMMDD/healthinfo.csv.gz
# ----------------------------------------------------------------------------------------
set -eu

echo "------------------------------------------------------------------------"
echo "START $0"
echo "------------------------------------------------------------------------"

# call common.sh
SCRIPT_DIR=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)
. "${SCRIPT_DIR}/common.sh"

# ロック処理
SCRIPT_NAME=$(basename "$0")
LOCK_FILE_NAME="${SCRIPT_NAME}.lock"
LOCK_FILE="${LOCK_DIR}/${LOCK_FILE_NAME}"
mkdir -p "$(dirname "$LOCK_FILE")"

exec 9>"${LOCK_FILE}"

if ! flock -n 9; then
  echo "[ERROR] dailyHealthInfoJob is already running."
  exit 50
fi

# 処理対象年月YYYYMMDD
DATE_OPTION_VALUE=$1
RUN_ID=$(create_run_id)

cd "${BASE_DIR}"
docker compose \
  --project-directory "${BASE_DIR}" \
  -f "${BASE_DIR}/${DOCKER_DIR}/docker-compose.yml" \
  run --rm ha-batch --spring.batch.job.name=dailyHealthInfoJob \
    "d=${DATE_OPTION_VALUE}" "run.id=${RUN_ID}" || check_result "dailyHealthInfoJob" "$?"

echo "------------------------------------------------------------------------"
echo "END $0"
echo "------------------------------------------------------------------------"

exit 0
