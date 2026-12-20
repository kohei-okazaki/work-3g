# 自由記述（例外本文、テスト入力、環境変数等）は出力しない。
function count(pattern, value) {
    if (!match($0, pattern)) return 0
    value = substr($0, RSTART, RLENGTH)
    gsub(/[^0-9]/, "", value)
    return value + 0
}
function totals(n, failed, skipped) {
    printf "summary tests=%d passed=%d failed=%d skipped=%d\n", n, n-failed-skipped, failed, skipped
}
{
    sub(/\r$/, "")
    gsub(/\033\[[0-9;]*m/, "")
}
/^\[(INFO|ERROR|WARNING)\] Tests run: [0-9]+, Failures: [0-9]+, Errors: [0-9]+, Skipped: [0-9]+ *$/ {
    tests += count("Tests run: [0-9]+")
    failures += count("Failures: [0-9]+") + count("Errors: [0-9]+")
    skips += count("Skipped: [0-9]+")
}
/^ha-[a-z]+(-[a-z]+)*: no new static analysis findings \([0-9]+ known\)$/ { print "summary", $0 }
/^\[INFO\] --- [a-z0-9.-]+:[0-9.]+:[a-zA-Z-]+ .* @ ha-[a-z]+(-[a-z]+)* ---$/ { print $(NF-1), $3 }
/^\[ERROR\] jp\.co\.ha\.[a-zA-Z0-9_.]+ / { print "JUnit", $2 }
/^Ran [0-9]+ tests? in / { tests = $2 }
/^(OK|FAILED)( |$)/ && tests {
    skips = count("skipped=[0-9]+") + count("expected failures=[0-9]+")
    sub(/expected failures=[0-9]+/, "")
    failures = count("failures=[0-9]+") + count("errors=[0-9]+") + count("unexpected successes=[0-9]+")
}
/^TOTAL +[0-9 ]+[0-9.]+% *$/ { print "summary coverage=" $NF }
/^ *Tests +[0-9]+ / {
    failures = count("[0-9]+ failed")
    skips = count("[0-9]+ skipped") + count("[0-9]+ todo")
    tests = count("[0-9]+ passed") + failures + skips
}
/^ *All files *\|/ {
    gsub(/ /, "")
    split($0, c, "|")
    if (c[2] c[3] c[4] c[5] ~ /^[0-9.]+$/)
        print "summary statements=" c[2] "% branches=" c[3] "% functions=" c[4] "% lines=" c[5] "%"
}
/^(FAIL|ERROR): test_[a-zA-Z0-9_]+ / { print $1, $2 }
/^test_[a-zA-Z0-9_]+ .* \.\.\. (ok|FAIL|ERROR)$/ { print $1, $NF }
/^=== (Terraform version|Format check|Initialization|Validation|TFLint|Validation completed) ===$/ { print }
/^Terraform v[0-9.]+$/ { print }
match($0, /Failed to query available provider packages|Failed to install provider|Unsupported Terraform Core version|Invalid reference|Unsupported argument|Missing required argument|Invalid expression|Could not retrieve the list of available versions/) { print substr($0, RSTART, RLENGTH) }
match($0, /[a-zA-Z0-9_-]+\.(java|vue|ts|mjs|js|py|tf)(:\[?[0-9,:\]]+| line [0-9]+)?/) {
    location = substr($0, RSTART, RLENGTH)
    if (!seen[location]++) print location
}
match($0, /[0-9]+:[0-9]+ +(error|warning)/) { print substr($0, RSTART, RLENGTH) }
match($0, /[a-zA-Z0-9_]+(Exception|Error)|TS[0-9]+|[A-Z]+[0-9][0-9][0-9] /) { print substr($0, RSTART, RLENGTH) }
/command not found/ { print "command not found" }
/No module named/ { print "Python module missing" }
match($0, /COMPILATION ERROR|BUILD FAILURE|Failed to execute goal|Could not resolve dependencies|Coverage failure|below global threshold|[0-9]+ new static analysis finding\(s\)|No tests were found|No test files found|No coverage data|No data to report|Missing script|would be reformatted/) {
    print substr($0, RSTART, RLENGTH)
}
END { if (tests) totals(tests, failures, skips) }
