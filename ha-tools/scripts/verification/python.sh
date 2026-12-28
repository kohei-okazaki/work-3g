#!/usr/bin/env bash
source "$(dirname "$0")/common.sh"
[[ $# == 1 ]] || usage 'ha_track | ha-calc-api | --all'
case $1 in
  --all) modules=(ha_track ha-calc-api) ;;
  ha_track|ha-calc-api) modules=("$1") ;;
  *) usage 'ha_track | ha-calc-api | --all' ;;
esac
export APP_ENV=local
for module in "${modules[@]}"; do
  verification_start "$module"
  cd "$root/$module"
  run "$module-ruff" python -m ruff check --no-fix --no-cache .
  run "$module-format" python -m ruff format --check --no-cache .
  if [[ $module == ha_track ]]; then
    run "$module-system" python manage.py check
    tests=(manage.py test -v 2)
  else
    tests=(-m unittest discover -s tests -v)
  fi
  run "$module-tests" python -m coverage run "${tests[@]}"
  run "$module-coverage" python -m coverage report
  run "$module-xml" python -m coverage xml
  verification_finish 0
done
