#!/bin/bash

# ----------------------------------------------------------------------------------------
# ai_health_analysis.sh
#
# 概要：週間・月間のAI健康分析を同じジョブで実行する。
#
# 引数：分析区分（WEEKLY または MONTHLY、必須）、分析終了日（YYYYMMDD、必須）
#
# input: MySQL の一般利用者、利用同意、健康情報・目標、運動、食事の記録
#
# output: MySQL の分析結果、実行履歴、利用枠と進捗
# ----------------------------------------------------------------------------------------
set -eu

echo "------------------------------------------------------------------------"
echo "START $0"
echo "------------------------------------------------------------------------"

SCRIPT_DIR=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)
. "${SCRIPT_DIR}/common.sh"

if [[ $# != 2 || ( $1 != WEEKLY && $1 != MONTHLY ) ]]; then
  echo "usage: $0 WEEKLY|MONTHLY YYYYMMDD" >&2
  exit 1
fi
export TZ=Asia/Tokyo
require_target_date "$2"
if [[ $2 > $(date -d yesterday +%Y%m%d) ]]; then
  echo "[ERROR] 分析終了日は日本時間の前日以前を指定してください。" >&2
  exit 1
fi

LOCK_FILE="${LOCK_DIR}/ai_health_analysis.lock"
mkdir -p -- "$(dirname "$LOCK_FILE")"
exec 9>"$LOCK_FILE"
if ! flock -n 9; then
  echo "[ERROR] aiHealthAnalysisBatchJob is already running." >&2
  exit 50
fi

RUN_ID=$(create_run_id)
cd "${BASE_DIR}"
docker compose \
  --project-directory "${BASE_DIR}" \
  -f "${BASE_DIR}/${DOCKER_DIR}/docker-compose.yml" \
  run --rm ha-batch --spring.batch.job.name=aiHealthAnalysisBatchJob \
    "analysisType=$1" "d=$2" "run.id=${RUN_ID}" || check_result "aiHealthAnalysisBatchJob" "$?"

echo "------------------------------------------------------------------------"
echo "END $0"
echo "------------------------------------------------------------------------"
