#!/usr/bin/env bash
source "$(dirname "$0")/common.sh"
(( $# == 0 )) || usage ''
verification_start ha-root-front
run eslint npm --prefix ha-root-front run lint
run typecheck npm --prefix ha-root-front run typecheck
run vitest npm --prefix ha-root-front run test:coverage -- --reporter=default --reporter=junit --outputFile=reports/junit.xml
verification_finish 0
