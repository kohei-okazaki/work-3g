#!/usr/bin/env bash
source "$(dirname "$0")/common.sh"
(( $# )) || usage 'MODULE [MODULE ...] | --all'

# CI の対象はジョブ単位で指定される。ローカルで共通層を変更した場合は全利用先を含める。
ci=false
if [[ $1 == --ci ]]; then
  [[ $# == 2 && $2 == ha-* ]] || usage '--ci MODULE'
  ci=true
  shift
fi
projects=
all=false
dashboard=false
for module in "$@"; do
  case $module in
    --all|ha-pom) all=true ;;
    ha-common|ha-db|ha-business) if ! $ci; then all=true; fi ;;
    ha-dashboard) dashboard=true ;;
    ha-api|ha-root-api|ha-batch) ;;
    *) usage 'MODULE [MODULE ...] | --all' ;;
  esac
  projects+="${projects:+,}:$module"
done
selection=()
if ! $all; then selection=(-pl "$projects" -am); fi

# ZIP の日本語ファイル名を扱えるロケールを確保する。
if [[ $(LC_ALL=C.UTF-8 locale charmap 2>/dev/null) == UTF-8 ]]; then
  export LC_ALL=C.UTF-8
else
  export LC_ALL=en_US.UTF-8
fi
[[ $(locale charmap) == UTF-8 ]] || { echo "UTF-8 locale required" >&2; exit 1; }

if $all; then
  verification_start ha-api ha-dashboard ha-batch ha-root-api
elif ! $ci; then
  verification_start "$@"
fi
if $all || $dashboard; then
  run dashboard-audit npm --prefix ha-dashboard run audit
fi
run java mvn -B -ntp -f ha-pom/pom.xml "${selection[@]}" clean verify -P local,ci-quality '-Dgroups=!integration'
verification_finish 0
