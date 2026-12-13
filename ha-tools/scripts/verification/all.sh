#!/usr/bin/env bash
source "$(dirname "$0")/common.sh"
(( $# == 0 )) || usage ''
options=()
if $verbose; then options=(--verbose); fi
for check in java python frontend terraform; do
  args=(--all)
  if [[ $check == frontend ]]; then args=(); fi
  bash "$scripts/$check.sh" "${options[@]}" "${args[@]}"
done
