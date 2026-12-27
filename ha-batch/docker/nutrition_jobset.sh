#!/usr/bin/env bash

# ----------------------------------------------------------------------------------------
# 栄養情報JobSet
#
# 概要：nutrition_import.shで食品成分表を取り込み、取込結果JSONを確認する。
#       新規公開（PUBLISHED）時のみnutrition_export.shで分析用ファイルを出力する。
#       重複（DUPLICATE）時や取込失敗時は出力バッチを実行しない。
#
# 引数：local YYYYMMDD requestId objectKey [retryOf]
#       localのみ指定可能。dev環境ではStep Functionsが各バッチを起動する。
#       YYYYMMDDは原本の配置日、requestIdは実行識別子、objectKeyはS3オブジェクトキー。
#       retryOfは再実行元の取込ID（任意）。
#
# input: S3.foods/import/YYYYMMDD/{承認済みファイル名}.xlsx
#
# output: MySQLの取込履歴、食品マスタ、公開情報
#         取込結果JSON（既定）     target/nutrition/results/{requestId}.json
#         分析用ファイル          S3.analysis/YYYYMMDD/（取込と同じバケット）
#                                圧縮CSV 4ファイル（同じ配置日は上書き）
# ----------------------------------------------------------------------------------------
set -eu

echo "------------------------------------------------------------------------"
echo "START $0"
echo "------------------------------------------------------------------------"

SCRIPT_DIR=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)
. "$SCRIPT_DIR/common.sh"

if [[ $# -lt 4 || $# -gt 5 || $1 != local ]]; then
  echo "usage: $0 local YYYYMMDD requestId objectKey [retryOf]" >&2
  exit 1
fi
command -v python3 >/dev/null || { echo "取込結果の確認に python3 が必要です" >&2; exit 1; }

# 非0終了（ロック競合を含む）では古い結果ファイルを参照しない。
bash "$SCRIPT_DIR/nutrition_import.sh" "$@"
receipt="${NUTRITION_RESULT_DIR:-$BASE_DIR/target/nutrition/results}/$3.json"
result=$(python3 - "$receipt" "$3" "$2" <<'PY'
import json
import sys

def valid_id(value):
    return type(value) is int and 0 < value <= 9007199254740991

try:
    with open(sys.argv[1], encoding="utf-8") as stream:
        data = json.load(stream)
except (OSError, ValueError):
    sys.exit("取込結果を読み込めません")
if (not isinstance(data, dict) or "publishedVersionId" not in data
        or data.get("requestId") != sys.argv[2] or data.get("targetDate") != sys.argv[3]
        or not valid_id(data.get("importId"))):
    sys.exit("取込結果が起動引数と一致しません")
version = data["publishedVersionId"]
if data.get("status") == "DUPLICATE" and version is None:
    print("DUPLICATE")
elif data.get("status") == "PUBLISHED" and valid_id(version):
    print(data["importId"], version)
else:
    sys.exit("取込結果が不正です")
PY
)
if [[ $result == DUPLICATE ]]; then
  echo "DUPLICATE"
  exit 0
fi
read -r import_id version_id <<< "$result"
exec bash "$SCRIPT_DIR/nutrition_export.sh" --importId "$import_id" --publishedVersionId "$version_id" --targetDate "$2"

echo "------------------------------------------------------------------------"
echo "END $0"
echo "------------------------------------------------------------------------"
