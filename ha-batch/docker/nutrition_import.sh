#!/usr/bin/env bash

# ----------------------------------------------------------------------------------------
# 栄養情報取込バッチ
#
# 概要：原本があれば同じ内容でも全件を検証後に洗い替える。未配置は正常終了。
#
# 引数：処理対象年月日（YYYYMMDD）
#
# input： S3 foods/import/YYYYMMDD/{承認済みファイル名}.xlsx
#
# output： MySQL FOOD_IMPORT_HISTORY と食品マスタ4表
# ----------------------------------------------------------------------------------------
set -eu

echo "------------------------------------------------------------------------"
echo "START $0"
echo "------------------------------------------------------------------------"

# call common.sh
SCRIPT_DIR=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)
. "${SCRIPT_DIR}/common.sh"

require_target_date "$@"
DATE_OPTION_VALUE=$1

# ロック処理
mkdir -p -- "${LOCK_DIR}"
exec 9>"${LOCK_DIR}/$(basename "$0").lock"
if ! flock -n 9; then
  echo "[ERROR] nutritionImportBatchJob is already running." >&2
  exit 50
fi

RUN_ID=$(create_run_id)
cd "${BASE_DIR}"
docker compose \
  --project-directory "${BASE_DIR}" \
  -f "${BASE_DIR}/${DOCKER_DIR}/docker-compose.yml" \
  run --rm ha-batch --spring.batch.job.name=nutritionImportBatchJob \
    "d=${DATE_OPTION_VALUE}" "run.id=${RUN_ID}" || check_result "nutritionImportBatchJob" "$?"

echo "------------------------------------------------------------------------"
echo "END $0"
echo "------------------------------------------------------------------------"
