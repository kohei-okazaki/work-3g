resource "aws_sqs_queue" "batch_scheduler_dlq" {
  count                     = local.batch_scheduler_count
  name                      = "${local.batch_scheduler_name}-dlq"
  message_retention_seconds = 1209600
  sqs_managed_sse_enabled   = true
}

# コンテナ起動前の停止、非0終了、強制停止を検出する。タスク本文は通知に含めない。
resource "aws_cloudwatch_event_rule" "batch_failure" {
  count = local.batch_scheduler_count
  name  = "${local.batch_scheduler_name}-failure"
  event_pattern = jsonencode({
    source        = ["aws.ecs"]
    account       = [data.aws_caller_identity.current.account_id]
    "detail-type" = ["ECS Task State Change"]
    detail = {
      clusterArn = [aws_ecs_cluster.main.arn]
      lastStatus = ["STOPPED"]
      taskDefinitionArn = [{
        prefix = "${local.nutrition_partition}:ecs:${local.nutrition_region_account}:task-definition/${aws_ecs_task_definition.batch.family}:"
      }]
      "$or" = [
        { stopCode = [{ "anything-but" = "EssentialContainerExited" }] },
        { containers = { exitCode = [{ numeric = ["<", 0] }, { numeric = [">", 0] }, { exists = false }] } },
      ]
    }
  })
}

locals {
  batch_monitoring_enabled = var.app_env == "dev" && (var.batch_alarm_topic_arn != "" || var.nutrition_import != null)
  batch_alarm_topic        = var.batch_alarm_topic_arn != "" ? var.batch_alarm_topic_arn : one(aws_sns_topic.nutrition[*].arn)
  batch_log_groups = merge({ batch = aws_cloudwatch_log_group.batch.name }, var.nutrition_import == null ? {} : {
    nutrition = aws_cloudwatch_log_group.nutrition[0].name
  })
}

# ECS 停止前に調査できるよう、起動側が1回だけ記録する警告を集計する。
resource "aws_cloudwatch_log_metric_filter" "batch_runtime" {
  for_each       = local.batch_monitoring_enabled ? local.batch_log_groups : {}
  name           = "${local.batch_scheduler_name}-runtime"
  log_group_name = each.value
  pattern        = "\"BATCH_RUNTIME_EXCEEDED\""

  metric_transformation {
    namespace = local.batch_scheduler_name
    name      = "RuntimeExceeded"
    value     = "1"
  }
}

# 一時的な配送再試行と成功は通知しない。DLQ への配送自体の失敗も検出する。
resource "aws_cloudwatch_metric_alarm" "batch" {
  for_each = local.batch_monitoring_enabled ? {
    InvocationsFailedToBeSentToDeadLetterCount = {
      namespace  = "AWS/Scheduler"
      dimensions = { ScheduleGroup = aws_scheduler_schedule_group.batch[0].name }
    }
    ApproximateNumberOfMessagesVisible = {
      namespace  = "AWS/SQS"
      dimensions = { QueueName = aws_sqs_queue.batch_scheduler_dlq[0].name }
    }
    MatchedEvents = {
      namespace  = "AWS/Events"
      dimensions = { RuleName = aws_cloudwatch_event_rule.batch_failure[0].name }
    }
    RuntimeExceeded = {
      namespace  = local.batch_scheduler_name
      dimensions = {}
    }
  } : {}
  alarm_name          = "${local.batch_scheduler_name}-${each.key}"
  alarm_description   = "dev ha-batch / ${each.key} / Logs: ${join(", ", values(local.batch_log_groups))}"
  namespace           = each.value.namespace
  metric_name         = each.key
  dimensions          = each.value.dimensions
  statistic           = each.key == "ApproximateNumberOfMessagesVisible" ? "Maximum" : "Sum"
  comparison_operator = "GreaterThanThreshold"
  threshold           = 0
  period              = 60
  evaluation_periods  = 1
  treat_missing_data  = "notBreaching"
  alarm_actions       = [local.batch_alarm_topic]
  depends_on          = [aws_sns_topic_policy.nutrition, aws_cloudwatch_log_metric_filter.batch_runtime]
}
