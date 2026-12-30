#!/usr/bin/env bash
# 外部ツールをスタブに置き換え、実データ・ネットワークに触れずに実行経路を検証する。
set -euo pipefail
trap 'echo "Verification test failed at line $LINENO" >&2' ERR
cd "$(dirname "$0")/../../.."
mkdir -p target/verification
tmp=$(mktemp -d "$PWD/target/verification/test.XXXXXXXX")
trap '[[ $tmp == "$PWD"/target/verification/test.???????? ]] && rm -rf -- "$tmp"' EXIT
v=ha-tools/scripts/verification
python3 -B "$v/test_security.py"
# JDBC URL と MySQLContainer の両方で、Compose と同じローカルタグを使用する。
mysql_image=$(awk '$1 == "image:" && $2 ~ /^mysql:/ {print $2}' ha-tools/docker/docker-compose.yml)
[[ -n $mysql_image ]]
[[ $(grep -rhoE --include='*.java' 'mysql:[[:alnum:]_.-]+' ha-*/src/test/java | sort -u) == "$mysql_image" ]]
helper=.agents/skills/terraform-development/scripts
mkdir -p "$tmp"/{bin,ha_track,ha-calc-api,"$v","$helper"}
cp "$v"/*.sh "$v/diagnostics.awk" "$tmp/$v/"
cp "$helper/validate.sh" "$tmp/$helper/"
for stack in 01_applications 02_analytics; do
  dir=$tmp/ha-infra/terraform/$stack
  mkdir -p "$dir"/{modules,environments/dev}
  touch "$dir/modules/main.tf" "$dir/environments/dev/"{main.tf,terraform.tfvars,terraform.tfstate}
done
cp ha-infra/terraform/.tflint.hcl "$tmp/ha-infra/terraform/"
export PATH="$tmp/bin:$PATH" TRACE="$tmp/calls"
for tool in mvn python npm terraform tflint docker; do
  cat > "$tmp/bin/$tool" <<'STUB'
#!/usr/bin/env bash
set -eu
echo "${0##*/} $*" >> "$TRACE"
echo 'do-not-log-this' >&2
case "${0##*/} $*" in
  mvn*) echo '[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 1' ;;
  python\ -m\ coverage\ run*) echo 'Ran 4 tests in 0.2s'; echo 'OK (skipped=1)' ;;
  npm*test:coverage*) echo ' Tests 3 passed | 1 skipped (4)' ;;
  terraform\ init*)
    [[ -f ../../modules/main.tf && ! -f terraform.tfvars && ! -f terraform.tfstate ]]
    [[ $* == 'init -backend=false -input=false -no-color' ]] ;;
  tflint*)
    if [[ $# == 0 ]]; then
      [[ -f ../../modules/main.tf ]]
    else
      [[ $# == 1 && $1 == --chdir=*/modules ]]
      cd "${1#--chdir=}"
    fi
    [[ -s .tflint.hcl && -f main.tf && ! -f terraform.tfvars && ! -f terraform.tfstate ]] ;;
esac
if [[ -n ${FAIL_AT:-} && "${0##*/} $*" == *"$FAIL_AT"* ]]; then
  echo 'example.py:5:2' >&2
  exit 37
fi
STUB
  chmod +x "$tmp/bin/$tool"
done

check() {
  local expected=$1 script=$2 actual=0
  shift 2
  : > "$TRACE"
  bash "$tmp/$v/$script.sh" "$@" > "$tmp/out" 2>&1 || actual=$?
  if [[ $actual != "$expected" ]] || grep -rq do-not-log-this "$tmp/out" "$tmp/target"; then
    echo "Unexpected exit code or unsafe output for $script ($actual)" >&2
    exit 1
  fi
  if (( expected == 37 )); then
    grep -q 'example.py:5:2' "$tmp/out"
    grep -q 'FAIL .*exit 37' "$tmp/out"
  fi
}

check 0 all
[[ $(grep -Fxc "docker build -f Dockerfile.mysql -t $mysql_image ." "$TRACE") == 1 ]]
[[ $(grep -c '^mvn ' "$TRACE") == 1 && $(grep -c 'coverage run' "$TRACE") == 2 ]]
[[ $(grep -c ' tests=4 passed=3 failed=0 skipped=1' "$tmp/out") == 4 ]]
[[ $(grep -c '^npm ' "$TRACE") == 4 && $(grep -c 'outputFile=reports/junit.xml' "$TRACE") == 1 ]]
[[ $(grep -c '^npm --prefix ha-root-front ' "$TRACE") == 3 ]]
[[ $(grep -c '^npm --prefix ha-dashboard run audit$' "$TRACE") == 1 ]]
[[ $(grep -c '^terraform validate -no-color' "$TRACE") == 2 ]]
[[ $(grep -c '^terraform fmt -check -recursive' "$TRACE") == 2 ]]
[[ $(grep -c '^tflint $' "$TRACE") == 2 ]]
[[ $(grep -c '^tflint --chdir=.*/modules$' "$TRACE") == 2 ]]
if grep -Eq 'apply|destroy|checkstyle:check|spotbugs:check' "$TRACE"; then exit 1; fi

# ツール別に失敗・エラーを合算し、スキップと区別する。
for result in \
  '[ERROR] Tests run: 5, Failures: 1, Errors: 1, Skipped: 1' \
  $'Ran 5 tests in 0.1s\nFAILED (failures=1, errors=1, skipped=1)' \
  ' Tests 2 failed | 2 passed | 1 skipped (5)'; do
  counts=$(awk -f "$v/diagnostics.awk" <<< "$result")
  [[ $counts == 'summary tests=5 passed=2 failed=2 skipped=1' ]]
done

# ハイフンを含むモジュール名も実行箇所と品質判定の要約に残す。
analysis='ha-root-api: no new static analysis findings (3 known)'
phase='[INFO] --- jacoco:0.8.14:check (jacoco-check) @ ha-root-api ---'
[[ $(awk -f "$v/diagnostics.awk" <<< "$analysis") == "summary $analysis" ]]
[[ $(awk -f "$v/diagnostics.awk" <<< "$phase") == 'ha-root-api jacoco:0.8.14:check' ]]

check 0 java ha-api ha-dashboard
grep -q '^docker build .*Dockerfile.mysql' "$TRACE"
grep -q '^npm --prefix ha-dashboard run audit$' "$TRACE"
grep -q -- '-pl :ha-api,:ha-dashboard -am clean verify -P local,ci-quality -Dgroups=!integration' "$TRACE"
check 0 java ha-db
if grep -q -- '-pl' "$TRACE"; then exit 1; fi
check 0 java --ci ha-root-api
grep -q '^docker build .*Dockerfile.mysql' "$TRACE"
grep -q -- '-pl :ha-root-api -am clean verify' "$TRACE"
check 2 java --ci ha-root-front
check 0 java --ci ha-db
if grep -q '^docker ' "$TRACE"; then exit 1; fi
if grep -q '^npm ' "$TRACE"; then exit 1; fi
grep -q -- '-pl :ha-db -am' "$TRACE"
check 2 java --ci ''
[[ ! -s $TRACE ]]
check 0 python ha-calc-api
grep -q unittest "$TRACE"
if grep -q manage.py "$TRACE"; then exit 1; fi
check 0 terraform --verbose 02_analytics
grep -q '=== Validation ===' "$tmp/out"
grep -q '=== TFLint ===' "$tmp/out"
FAIL_AT=tflint check 37 terraform 01_applications
FAIL_AT=--chdir= check 37 terraform 02_analytics
grep -q 'FAIL 02_analytics-modules (exit 37)' "$tmp/out"
for script in java python frontend terraform all; do
  check 2 "$script" invalid
  [[ ! -s $TRACE ]]
done
FAIL_AT=verify check 37 java ha-api
if grep -q '^docker ' "$TRACE"; then exit 1; fi
FAIL_AT=Dockerfile.mysql check 37 java --ci ha-root-api
if grep -q '^mvn ' "$TRACE"; then exit 1; fi
FAIL_AT=audit check 37 java --ci ha-dashboard
if grep -q '^mvn ' "$TRACE"; then exit 1; fi
FAIL_AT=manage.py check 37 python --verbose ha_track
FAIL_AT=typecheck check 37 frontend
FAIL_AT=validate check 37 terraform 01_applications
FAIL_AT=lint check 37 all
if grep -Eq 'typecheck|terraform' "$TRACE"; then exit 1; fi
echo 'PASS verification scripts'
