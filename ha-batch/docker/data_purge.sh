#!/bin/bash

# ----------------------------------------------------------------------------------------
# data_purge.sh
#
# 概要：期限切れのAI健康分析と未完了試行を整理し、設定対象の論理削除済みデータを削除する。
#
# 引数：なし
#
# input: MySQL の AI_HEALTH_ANALYSIS 関連表、DASHBOARD_USER_INFO、API_LOG
#
# output: 保留件数とジョブの終了状態
# ----------------------------------------------------------------------------------------
set -eu

echo "------------------------------------------------------------------------"
echo "START $0"
echo "------------------------------------------------------------------------"

# call common.sh
SCRIPT_DIR=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)
. "${SCRIPT_DIR}/common.sh"

RUN_ID=$(create_run_id)

# ロック処理
SCRIPT_NAME=$(basename "$0")
LOCK_FILE_NAME="${SCRIPT_NAME}.lock"
LOCK_FILE="${LOCK_DIR}/${LOCK_FILE_NAME}"
mkdir -p "$(dirname "$LOCK_FILE")"

exec 9>"${LOCK_FILE}"

if ! flock -n 9; then
  echo "[ERROR] dataPurgeBatchJob is already running."
  exit 50
fi

cd "${BASE_DIR}"
docker compose \
  --project-directory "${BASE_DIR}" \
  -f "${BASE_DIR}/${DOCKER_DIR}/docker-compose.yml" \
  run --rm ha-batch --spring.batch.job.name=dataPurgeBatchJob \
    "run.id=${RUN_ID}"

echo "------------------------------------------------------------------------"
echo "END $0"
echo "------------------------------------------------------------------------"
