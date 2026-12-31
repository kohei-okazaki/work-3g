# 推論ログは有効にしない。実通信時だけ東京の標準メトリクスを既存の運用 SNS へ接続する。
resource "aws_cloudwatch_metric_alarm" "bedrock" {
  for_each = local.bedrock_live ? toset([
    "InvocationClientErrors", "InvocationServerErrors", "InvocationThrottles", "InvocationLatency"
  ]) : toset([])
  alarm_name          = "${local.batch_scheduler_name}-bedrock-${each.key}"
  alarm_description   = "dev Dashboard / Batch / Bedrock ${each.key}"
  namespace           = "AWS/Bedrock"
  metric_name         = each.key
  dimensions          = { ModelId = var.ai_health.model_id }
  statistic           = each.key == "InvocationLatency" ? "Maximum" : "Sum"
  comparison_operator = "GreaterThanOrEqualToThreshold"
  threshold           = each.key == "InvocationLatency" ? var.ai_health.attempt_timeout_ms : 1
  period              = 300
  evaluation_periods  = 1
  treat_missing_data  = "notBreaching"
  alarm_actions       = [local.batch_alarm_topic]
  depends_on          = [aws_sns_topic_policy.nutrition]
}

# 5分間の Standard 推論単価による概算。請求集計やアプリの予約・精算とは独立する。
resource "aws_cloudwatch_metric_alarm" "bedrock_cost" {
  count               = local.bedrock_live && var.ai_health.price != null ? 1 : 0
  alarm_name          = "${local.batch_scheduler_name}-bedrock-cost"
  alarm_description   = "dev Bedrock / estimated USD in 5 minutes"
  comparison_operator = "GreaterThanOrEqualToThreshold"
  threshold           = var.ai_health.monthly_budget_usd * var.ai_health.cost_alarm_percent / 100
  evaluation_periods  = 1
  treat_missing_data  = "notBreaching"
  alarm_actions       = [local.batch_alarm_topic]
  depends_on          = [aws_sns_topic_policy.nutrition]

  metric_query {
    id = "estimated"
    expression = join(" + ", [
      "tokensin * ${var.ai_health.price.input_rate} / 1000000",
      "tokensout * ${var.ai_health.price.output_rate} / 1000000",
      "calls * ${var.ai_health.price.max_additional_usd}",
    ])
    return_data = true
  }

  dynamic "metric_query" {
    for_each = { tokensin = "InputTokenCount", tokensout = "OutputTokenCount", calls = "Invocations" }
    content {
      id          = metric_query.key
      return_data = false
      metric {
        namespace   = "AWS/Bedrock"
        metric_name = metric_query.value
        dimensions  = { ModelId = var.ai_health.model_id }
        period      = 300
        stat        = "Sum"
      }
    }
  }
}

# 月中に推論を停止しても通知を維持できる。既存の予算を使う場合は新設しない。
resource "aws_budgets_budget" "bedrock" {
  count        = var.app_env == "dev" && length(var.ai_health.budget_emails) > 0 && var.ai_health.existing_budget_name == "" ? 1 : 0
  name         = "${local.resource_prefix}-bedrock-monthly"
  budget_type  = "COST"
  time_unit    = "MONTHLY"
  limit_amount = tostring(var.ai_health.monthly_budget_usd)
  limit_unit   = "USD"

  cost_filter {
    name   = "Service"
    values = ["Amazon Bedrock"]
  }

  dynamic "notification" {
    for_each = concat(
      [for percent in var.ai_health.actual_percentages : { type = "ACTUAL", threshold = percent }],
      [{ type = "FORECASTED", threshold = var.ai_health.forecast_percentage }]
    )
    content {
      notification_type          = notification.value.type
      threshold                  = notification.value.threshold
      threshold_type             = "PERCENTAGE"
      comparison_operator        = "GREATER_THAN"
      subscriber_email_addresses = sensitive(var.ai_health.budget_emails)
    }
  }
}
