#!/usr/bin/env bash
# 追加検証を明示的に実行するときだけ使う。Hook イベントからは起動しない。
source "$(dirname "$0")/../verification/common.sh"
(( $# == 1 )) || usage 'CHECK'
case $1 in
  contract) check=(mvn -B -ntp -f ha-pom/pom.xml -pl :ha-api -am test -P local -Dgroups=integration) ;;
  mysql) check=(mvn -B -ntp -f ha-pom/pom.xml -pl :ha-db -am test -P local -Dgroups=integration -Dha.mysql.integration=true) ;;
  playwright) check=(npm --prefix ha-dashboard run test:e2e) ;;
  front-e2e)
    export PLAYWRIGHT_JUNIT_OUTPUT_FILE="$root/ha-root-front/reports/e2e.xml"
    check=(npm --prefix ha-root-front run test:e2e -- --reporter=junit) ;;
  audit-npm|audit-iac) check=(python3 "$scripts/security.py" "${1#audit-}") ;;
  audit-tools|audit-python) check=(bash "$scripts/audit-python.sh" "${1#audit-}") ;;
  hooks) check=("$record_python" -B -m unittest discover -s ha-tools/scripts/codex) ;;
  scripts) check=(bash "$scripts/test.sh") ;;
  *) usage 'contract|mysql|playwright|front-e2e|audit-npm|audit-iac|audit-tools|audit-python|hooks|scripts' ;;
esac
verification_start "$1"
code=0
"${check[@]}" || code=$?
verification_finish "$code"
exit "$code"
