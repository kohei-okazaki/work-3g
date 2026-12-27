#!/usr/bin/env bash

# ----------------------------------------------------------------------------------------
# 栄養情報取込バッチ
#
# 概要：S3から日本食品標準成分表のExcel原本を取得し、検証に成功した食品マスタをMySQLに登録・公開する。
#       同じ原本が公開済みの場合は重複として登録をスキップする。
#
# 引数：local|s3 YYYYMMDD requestId objectKey [retryOf]
#       localはローカル環境、s3はdev環境で実行する。
#       YYYYMMDDは原本の配置日、requestIdは実行識別子、objectKeyはS3オブジェクトキー。
#       retryOfは再実行元の取込ID（任意）。
#
# input: S3.foods/import/YYYYMMDD/{承認済みファイル名}.xlsx（両環境とも共通設定のバケット）
#
# output: MySQL.FOOD_IMPORT_HISTORY, FOOD_VERSION, FOOD_PUBLICATION
#         MySQL.FOOD_CATEGORY_MT, FOOD_MT, NUTRIENT_MT, FOOD_NUTRITION_MT
#         取込結果JSON（localの既定） target/nutrition/results/{requestId}.json
#         取込結果JSON（s3）          S3.foods/results/{requestId}.json
# ----------------------------------------------------------------------------------------
set -eu

echo "------------------------------------------------------------------------"
echo "START $0"
echo "------------------------------------------------------------------------"

SCRIPT_DIR=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)
. "${SCRIPT_DIR}/common.sh"

usage() {
  echo "usage: $0 local|s3 YYYYMMDD requestId objectKey [retryOf]" >&2
  exit 1
}

[[ $# -ge 4 && $# -le 5 && $2 =~ ^[1-9][0-9]{7}$ && $3 =~ ^[A-Za-z0-9_-]{1,128}$ ]] || usage
[[ $4 =~ ^foods/import/$2/[A-Za-z0-9._-]+\.xlsx$ ]] || usage
args=(--spring.batch.job.name=nutritionImportBatchJob "run.id=$(create_run_id)" "targetDate=$2" "requestId=$3" "objectKey=$4")
if [[ $# == 5 ]]; then
  [[ $5 =~ ^[1-9][0-9]*$ ]] || usage
  args+=("retryOf=$5")
fi
case "$1" in
  local)
    result_dir="${NUTRITION_RESULT_DIR:-$BASE_DIR/target/nutrition/results}"
    mkdir -p -- "$result_dir" "$LOCK_DIR"
    result_dir=$(realpath -e -- "$result_dir")
    exec 9>"$LOCK_DIR/nutrition_import.sh.lock"
    flock -n -E 50 9
    cd "$BASE_DIR"
    docker compose --project-directory "$BASE_DIR" -f "$BASE_DIR/$DOCKER_DIR/docker-compose.yml" \
      run --rm -v "$result_dir:/results" ha-batch "${args[@]}" || exit 1
    [[ -s "$result_dir/$3.json" ]] || exit 1
    ;;
  s3)
    [[ ${SPRING_PROFILES_ACTIVE:-} == dev ]] || usage
    java -jar "${NUTRITION_BATCH_JAR:-/work/batch-1.0.0.jar}" "${args[@]}" || exit 1
    ;;
  *) usage ;;
esac

echo "------------------------------------------------------------------------"
echo "END $0"
echo "------------------------------------------------------------------------"
