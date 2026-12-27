#!/usr/bin/env bash

# ----------------------------------------------------------------------------------------
# 栄養情報ファイル連携バッチ
#
# 概要：取込IDに対応する公開済みの食品マスタ4表を分析用のCSVファイルに出力し、gzipで圧縮する。
#       圧縮した4ファイルを取込と同じS3バケットに保存し、転送した内容を照合する。
#
# 引数：[local|s3] --importId ID [--publishedVersionId ID --targetDate YYYYMMDD]
#       local（既定）はDocker Compose、s3はdev環境で起動する。
#       --importIdには成功した取込処理のIDを指定する。
#       公開版IDと原本の配置日は組で指定する。省略時は取込履歴から取得する。
#
# input: MySQL.FOOD_IMPORT_HISTORY, FOOD_VERSION
#        MySQL.FOOD_CATEGORY_MT, FOOD_MT, NUTRIENT_MT, FOOD_NUTRITION_MT
#
# output: S3.analysis/YYYYMMDD/（取込と同じバケット、原本の配置日）
#         food_category.csv.gz, food.csv.gz, nutrient.csv.gz, food_nutrition.csv.gz
#         同じ配置日の再実行では、退避せずに同じキーのファイルを上書きする。
# ----------------------------------------------------------------------------------------
set -eu

echo "------------------------------------------------------------------------"
echo "START $0"
echo "------------------------------------------------------------------------"

SCRIPT_DIR=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)
. "$SCRIPT_DIR/common.sh"

usage() {
  echo "usage: $0 [local|s3] --importId ID [--publishedVersionId ID --targetDate YYYYMMDD]" >&2
  exit 1
}

mode=local
if [[ ${1:-} == s3 || ${1:-} == local ]]; then mode=$1; shift; fi
[[ $# == 2 || $# == 6 ]] || usage
[[ $1 == --importId && $2 =~ ^[1-9][0-9]{0,18}$ ]] || usage
args=(--spring.batch.job.name=nutritionExportBatchJob "run.id=$(create_run_id)" "importId=$2")
if [[ $# == 6 ]]; then
  [[ $3 == --publishedVersionId && $4 =~ ^[1-9][0-9]{0,18}$ && $5 == --targetDate && $6 =~ ^[1-9][0-9]{7}$ ]] || usage
  args+=("publishedVersionId=$4" "targetDate=$6")
fi

if [[ $mode == s3 ]]; then
  [[ ${SPRING_PROFILES_ACTIVE:-} == dev ]] || usage
  exec java -jar "${NUTRITION_BATCH_JAR:-/work/batch-1.0.0.jar}" "${args[@]}"
fi
cd "$BASE_DIR"
exec docker compose --project-directory "$BASE_DIR" -f "$BASE_DIR/$DOCKER_DIR/docker-compose.yml" \
  run --rm ha-batch "${args[@]}"

echo "------------------------------------------------------------------------"
echo "END $0"
echo "------------------------------------------------------------------------"
