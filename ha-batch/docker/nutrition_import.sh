#!/usr/bin/env bash
# 栄養情報取込。配置日、起動識別子、原本の指定を実行環境ごとに分ける。
set -eu

SCRIPT_DIR=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)
. "${SCRIPT_DIR}/common.sh"

usage() {
  echo "usage: $0 local YYYYMMDD requestId filePath [retryOf]" >&2
  echo "       $0 s3 YYYYMMDD requestId bucketName objectKey versionId [eventId [retryOf]]" >&2
  exit 1
}

[[ $# -ge 4 && $2 =~ ^[0-9]{8}$ && $3 =~ ^[A-Za-z0-9_-]{1,128}$ ]] || usage
args=(--spring.batch.job.name=nutritionImportBatchJob "run.id=$(create_run_id)" "targetDate=$2" "requestId=$3")
case "$1" in
  local)
    [[ $# -le 5 ]] || usage
    input_dir=$(realpath -e -- "${NUTRITION_INPUT_DIR:-$BASE_DIR/target/nutrition/input}")
    result_dir="${NUTRITION_RESULT_DIR:-$BASE_DIR/target/nutrition/results}"
    file_name=$(basename -- "$4")
    [[ $(realpath -e -- "$(dirname -- "$4")") == "$input_dir" && $file_name == *.xlsx && $file_name != *,* ]] || usage
    args+=("filePath=/input/$file_name")
    if [[ $# == 5 ]]; then args+=("retryOf=$5"); fi
    mkdir -p -- "$result_dir" "$LOCK_DIR"
    result_dir=$(realpath -e -- "$result_dir")
    [[ "$result_dir" != "$input_dir" ]] || usage
    exec 9>"$LOCK_DIR/nutrition_import.sh.lock"
    flock -n -E 50 9
    cd "$BASE_DIR"
    docker compose --project-directory "$BASE_DIR" -f "$BASE_DIR/$DOCKER_DIR/docker-compose.yml" \
      run --rm -v "$input_dir:/input:ro" -v "$result_dir:/results" ha-batch "${args[@]}" || exit 1
    [[ -s "$result_dir/$3.json" ]] || exit 1
    ;;
  s3)
    [[ $# -ge 6 && $# -le 8 && ${SPRING_PROFILES_ACTIVE:-} == dev ]] || usage
    args+=("bucketName=$4" "objectKey=$5" "versionId=$6")
    if [[ $# -ge 7 ]]; then args+=("eventId=$7"); fi
    if [[ $# == 8 ]]; then args+=("retryOf=$8"); fi
    java -jar "${NUTRITION_BATCH_JAR:-/work/batch-1.0.0.jar}" "${args[@]}" || exit 1
    ;;
  *) usage ;;
esac
