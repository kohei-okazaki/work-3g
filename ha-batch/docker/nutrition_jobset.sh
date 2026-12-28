#!/usr/bin/env bash

# ----------------------------------------------------------------------------------------
# 栄養情報JobSet
#
# 概要：取込ジョブが同一プロセスで新規公開時だけ分析出力ジョブを起動する。
#       重複・異常時には連携しない。
#
# 引数：local YYYYMMDD requestId objectKey [retryOf]
#       localのみ指定可能。dev環境ではEventBridge Scheduler が ECS を起動する。
#       YYYYMMDDは原本の配置日、requestIdは実行識別子、objectKeyはS3オブジェクトキー。
#       retryOfは再実行元の取込ID（任意）。
#
# input: S3.foods/import/YYYYMMDD/{承認済みファイル名}.xlsx
#
# output: MySQLの取込履歴、食品マスタ、公開情報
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
exec bash "$SCRIPT_DIR/nutrition_import.sh" --export "$@"

echo "------------------------------------------------------------------------"
echo "END $0"
echo "------------------------------------------------------------------------"
