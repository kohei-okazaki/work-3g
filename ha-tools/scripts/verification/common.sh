#!/usr/bin/env bash
# 各検証の入口から source する。呼び出し元の作業ディレクトリに依存しない。
set -euo pipefail
scripts=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)
cd "$scripts/../../.."
root=$PWD
verbose=false
if [[ ${1:-} == --verbose ]]; then
  verbose=true
  shift
fi

usage() {
  echo "Usage: bash ${0##*/} [--verbose] $1" >&2
  exit 2
}

# Codex の開始状態があるローカル実行だけ記録する。検証コマンドや引数は渡さない。
record_id=
recorder="$scripts/../codex/verification.py"
record_python=python3
if [[ ${OSTYPE:-} == msys* ]]; then record_python=python; fi
verification_start() {
  record_id=
  if [[ -n ${CODEX_THREAD_ID:-} && -z ${CI:-} && -z ${CODEBUILD_BUILD_ID:-} &&
        -d "$root/target/codex-hooks-v1" && -f "$recorder" ]]; then
    if ! record_id=$("$record_python" -ISB "$recorder" begin "$@" 2>/dev/null); then
      record_id=
      echo 'Codex: verification start not recorded' >&2
    fi
    record_id=${record_id%$'\r'}
  fi
}

verification_finish() {
  if [[ -n $record_id ]]; then
    if ! "$record_python" -ISB "$recorder" finish "$record_id" "$1" "${2:-}" 2>/dev/null; then
      echo 'Codex: verification result unavailable' >&2
    fi
    record_id=
  fi
}

# 標準出力・標準エラーにはテストデータが含まれ得る。保存前に診断情報を抽出する。
run() {
  local step=$1 log status code=0
  shift
  mkdir -p "$root/target/verification"
  log=$(mktemp "$root/target/verification/$step.XXXXXX")
  if $verbose; then echo "RUN $step (${log#"$root/"})"; fi
  if ! "$@" 2>&1 | LC_ALL=C awk -f "$scripts/diagnostics.awk" > "$log"; then
    status=("${PIPESTATUS[@]}")
    code=${status[0]}
    if (( status[1] )); then
      echo "Failed to record diagnostics ($step)" >&2
      if (( !code )); then code=${status[1]}; fi
    fi
  fi
  if $verbose; then
    cat "$log"
  elif (( code )); then
    tail -n 15 "$log" >&2
  else
    sed -n '/^summary /p' "$log"
  fi
  if (( code )); then
    if [[ -n $record_id ]] && grep -Eq '^(command not found|Python module missing)$' "$log"; then
      verification_finish "$code" missing-tool
    else
      verification_finish "$code" "$step"
    fi
    echo "FAIL $step (exit $code) ${log#"$root/"}" >&2
    return "$code"
  fi
  echo "PASS $step"
}
