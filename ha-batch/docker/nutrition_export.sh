#!/usr/bin/env bash

# ----------------------------------------------------------------------------------------
# 栄養情報ファイル連携バッチ
# 概要：更新の有無によらず公開中の食品マスタを gzip 圧縮した CSV で保存し照合する。
# 引数：処理対象年月日（YYYYMMDD）
# 入力：MySQL FOOD_PUBLICATION、FOOD_VERSION、FOOD_IMPORT_HISTORY
#       FOOD_CATEGORY_MT、FOOD_MT、NUTRIENT_MT、FOOD_NUTRITION_MT
# 出力：S3 analysis/YYYYMMDD/ 直下の food_category.csv.gz、food.csv.gz、
#       nutrient.csv.gz、food_nutrition.csv.gz
# ----------------------------------------------------------------------------------------
set -eu

echo "------------------------------------------------------------------------"
echo "START $0"
echo "------------------------------------------------------------------------"

SCRIPT_DIR=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)
. "${SCRIPT_DIR}/common.sh"

require_target_date "$@"
DATE_OPTION_VALUE=$1

mkdir -p -- "${LOCK_DIR}"
exec 9>"${LOCK_DIR}/$(basename "$0").lock"
if ! flock -n 9; then
  echo "[ERROR] nutritionExportBatchJob is already running." >&2
  exit 50
fi

RUN_ID=$(create_run_id)
cd "${BASE_DIR}"
docker compose \
  --project-directory "${BASE_DIR}" \
  -f "${BASE_DIR}/${DOCKER_DIR}/docker-compose.yml" \
  run --rm ha-batch --spring.batch.job.name=nutritionExportBatchJob \
    "d=${DATE_OPTION_VALUE}" "run.id=${RUN_ID}" || check_result "nutritionExportBatchJob" "$?"

echo "------------------------------------------------------------------------"
echo "END $0"
echo "------------------------------------------------------------------------"
