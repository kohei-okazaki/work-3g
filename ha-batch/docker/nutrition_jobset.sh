#!/usr/bin/env bash

# ----------------------------------------------------------------------------------------
# 栄養情報JobSet
# 概要：栄養情報取込バッチだけを起動する。未配置は正常終了。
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

bash "${SCRIPT_DIR}/nutrition_import.sh" "${DATE_OPTION_VALUE}" || check_result "nutritionImportBatchJob" "$?"

echo "------------------------------------------------------------------------"
echo "END $0"
echo "------------------------------------------------------------------------"
