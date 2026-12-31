#!/usr/bin/env bash

# ----------------------------------------------------------------------------------------
# 日次データ分析連携JobSet
#
# 概要：健康情報、ユーザ情報、API通信ログ、バッチ実行ログ、栄養情報の順に連携する。
#
# 引数：処理対象年月日（YYYYMMDD）
#
# 入力：MySQL HEALTH_INFO、DASHBOARD_USER_INFO、API_LOG、バッチ実行履歴、現在の食品マスタ4表
#
# 出力：S3 analysis/YYYYMMDD/
#       health_info.csv.gz
#       user.csv.gz
#       api_log.csv.gz
#       batch_log.csv.gz
#       food_category.csv.gz
#       food.csv.gz
#       nutrient.csv.gz
#       food_nutrition.csv.gz
# ----------------------------------------------------------------------------------------
set -eu

echo "------------------------------------------------------------------------"
echo "START $0"
echo "------------------------------------------------------------------------"

SCRIPT_DIR=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)
. "${SCRIPT_DIR}/common.sh"

require_target_date "$@"
DATE_OPTION_VALUE=$1

bash "${SCRIPT_DIR}/daily_analysis_health_info.sh" "${DATE_OPTION_VALUE}" || check_result "dailyHealthInfoJob" "$?"
bash "${SCRIPT_DIR}/daily_analysis_user.sh" "${DATE_OPTION_VALUE}" || check_result "dailyUserJob" "$?"
bash "${SCRIPT_DIR}/daily_analysis_api_log.sh" "${DATE_OPTION_VALUE}" || check_result "dailyApiLogJob" "$?"
bash "${SCRIPT_DIR}/daily_analysis_batch_log.sh" "${DATE_OPTION_VALUE}" || check_result "dailyBatchLogJob" "$?"
bash "${SCRIPT_DIR}/daily_analysis_nutrition.sh" "${DATE_OPTION_VALUE}" || check_result "dailyNutritionJob" "$?"

echo "------------------------------------------------------------------------"
echo "END $0"
echo "------------------------------------------------------------------------"
