#!/usr/bin/env bash
set -euo pipefail

: "${AWS_DEFAULT_REGION:?Set AWS_DEFAULT_REGION in the Commands action}"
: "${ECS_CLUSTER_NAME:?Set ECS_CLUSTER_NAME in the Commands action}"
: "${ECS_SERVICE_NAME:?Set ECS_SERVICE_NAME in the Commands action}"
exec python3 "$(dirname "$0")/deploy_ecs.py" DashboardContainer
