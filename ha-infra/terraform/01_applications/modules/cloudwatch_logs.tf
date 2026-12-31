resource "aws_cloudwatch_log_group" "dashboard" {
  name              = "/ecs/${local.resource_prefix}/ha-dashboard"
  retention_in_days = var.ai_health.log_retention_days
}

resource "aws_cloudwatch_log_group" "api" {
  name              = "/ecs/${local.resource_prefix}/ha-api"
  retention_in_days = 1
}

resource "aws_cloudwatch_log_group" "root_api" {
  name              = "/ecs/${local.resource_prefix}/ha-root-api"
  retention_in_days = 1
}

resource "aws_cloudwatch_log_group" "track" {
  name              = "/ecs/${local.resource_prefix}/ha-track"
  retention_in_days = 1
}

resource "aws_cloudwatch_log_group" "batch" {
  name              = "/ecs/${local.resource_prefix}/ha-batch"
  retention_in_days = var.ai_health.log_retention_days
}
