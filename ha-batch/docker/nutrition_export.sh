#!/usr/bin/env bash
# 取込IDだけで版と配置日を復元する。JobSet は両方を指定して元の取込と照合する。
set -eu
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
output_dir="${NUTRITION_OUTPUT_DIR:-$BASE_DIR/target/nutrition/output}"
mkdir -p -- "$output_dir"
output_dir=$(realpath -e -- "$output_dir")
cd "$BASE_DIR"
exec docker compose --project-directory "$BASE_DIR" -f "$BASE_DIR/$DOCKER_DIR/docker-compose.yml" \
  run --rm -v "$output_dir:/output" ha-batch "${args[@]}"
