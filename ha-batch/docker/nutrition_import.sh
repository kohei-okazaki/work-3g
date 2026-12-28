#!/usr/bin/env bash

# ----------------------------------------------------------------------------------------
# 栄養情報取込バッチ
# 概要：原本があれば同じ内容でも全件を新版に登録し、検証後に公開する。未配置は正常終了。
# 引数：処理対象年月日（YYYYMMDD）
# 入力：S3 foods/import/YYYYMMDD/{承認済みファイル名}.xlsx
# 出力：MySQL FOOD_IMPORT_HISTORY、FOOD_VERSION、FOOD_PUBLICATION と食品マスタ4表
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
