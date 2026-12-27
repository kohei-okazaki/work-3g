# 既存の aws_s3_bucket_notification.eventbridge は共有し、月次分析とは別のルールにする。
resource "aws_cloudwatch_event_rule" "nutrition" {
  count = local.nutrition_count
  name  = "${local.nutrition_name}-created"
  state = var.nutrition_import.enabled ? "ENABLED" : "DISABLED"

  event_pattern = jsonencode({
    source        = ["aws.s3"]
    account       = [data.aws_caller_identity.current.account_id]
    "detail-type" = ["Object Created"]
    detail = {
      bucket = { name = [aws_s3_bucket.app_data.id] }
      object = { key = [{ wildcard = "foods/import/*/${local.nutrition_file}" }] }
    }
  })

  depends_on = [aws_s3_bucket_notification.eventbridge, aws_s3_bucket_versioning.app_data]
}

resource "aws_iam_role" "nutrition_events" {
  count = local.nutrition_count
  name  = "${local.nutrition_name}-events"
  assume_role_policy = jsonencode({
    Version = "2012-10-17"
    Statement = [{
      Effect    = "Allow"
      Action    = "sts:AssumeRole"
      Principal = { Service = "events.amazonaws.com" }
      Condition = {
        StringEquals = { "aws:SourceAccount" = data.aws_caller_identity.current.account_id }
        ArnEquals    = { "aws:SourceArn" = aws_cloudwatch_event_rule.nutrition[0].arn }
      }
    }]
  })
}

resource "aws_iam_role_policy" "nutrition_events" {
  count = local.nutrition_count
  name  = "${local.nutrition_name}-start"
  role  = aws_iam_role.nutrition_events[0].id
  policy = jsonencode({
    Version = "2012-10-17"
    Statement = [{
      Effect   = "Allow"
      Action   = "states:StartExecution"
      Resource = aws_sfn_state_machine.nutrition[0].arn
    }]
  })
}

resource "aws_sqs_queue" "nutrition_dlq" {
  count                     = local.nutrition_count
  name                      = "${local.nutrition_name}-dlq"
  message_retention_seconds = 1209600
  sqs_managed_sse_enabled   = true
}

resource "aws_sqs_queue_policy" "nutrition_dlq" {
  count     = local.nutrition_count
  queue_url = aws_sqs_queue.nutrition_dlq[0].id
  policy = jsonencode({
    Version = "2012-10-17"
    Statement = [{
      Effect    = "Allow"
      Action    = "sqs:SendMessage"
      Resource  = aws_sqs_queue.nutrition_dlq[0].arn
      Principal = { Service = "events.amazonaws.com" }
      Condition = {
        ArnEquals    = { "aws:SourceArn" = aws_cloudwatch_event_rule.nutrition[0].arn }
        StringEquals = { "aws:SourceAccount" = data.aws_caller_identity.current.account_id }
      }
    }]
  })
}

resource "aws_cloudwatch_event_target" "nutrition" {
  count     = local.nutrition_count
  rule      = aws_cloudwatch_event_rule.nutrition[0].name
  target_id = "NutritionImport"
  arn       = aws_sfn_state_machine.nutrition[0].arn
  role_arn  = aws_iam_role.nutrition_events[0].arn

  dead_letter_config {
    arn = aws_sqs_queue.nutrition_dlq[0].arn
  }
  retry_policy {
    maximum_event_age_in_seconds = 3600
    maximum_retry_attempts       = 2
  }

  depends_on = [
    aws_iam_role_policy.nutrition_events,
    aws_sqs_queue_policy.nutrition_dlq,
    aws_chatbot_slack_channel_configuration.nutrition,
  ]
}

locals {
  nutrition_alarm_source = {
    StringEquals = { "aws:SourceAccount" = data.aws_caller_identity.current.account_id }
    ArnLike      = { "aws:SourceArn" = "${local.nutrition_partition}:cloudwatch:${local.nutrition_region_account}:alarm:${local.nutrition_name}-*" }
  }
}

# 月次分析基盤の作成・削除から独立して受信する。運用チャンネルは通知専用とする。
resource "aws_kms_key" "nutrition_operations" {
  count               = local.nutrition_count
  description         = "Nutrition logs and failure notifications for ${local.resource_prefix}"
  enable_key_rotation = true
  policy = jsonencode({
    Version = "2012-10-17"
    Statement = [
      {
        Effect    = "Allow"
        Principal = { AWS = "${local.nutrition_partition}:iam::${data.aws_caller_identity.current.account_id}:root" }
        Action    = "kms:*"
        Resource  = "*"
      },
      {
        Effect    = "Allow"
        Principal = { Service = "logs.${data.aws_region.current.region}.amazonaws.com" }
        Action    = ["kms:Encrypt", "kms:Decrypt", "kms:ReEncrypt*", "kms:GenerateDataKey*", "kms:DescribeKey"]
        Resource  = "*"
        Condition = {
          ArnEquals = {
            "kms:EncryptionContext:aws:logs:arn" = [
              "${local.nutrition_partition}:logs:${local.nutrition_region_account}:log-group:/ecs/${local.nutrition_name}",
              "${local.nutrition_partition}:logs:${local.nutrition_region_account}:log-group:/aws/vendedlogs/states/${local.nutrition_name}",
            ]
          }
        }
      },
      {
        Effect    = "Allow"
        Principal = { AWS = aws_iam_role.nutrition_execution[0].arn }
        Action    = ["kms:Encrypt", "kms:Decrypt", "kms:GenerateDataKey"]
        Resource  = "*"
        Condition = { StringEquals = {
          "kms:ViaService"                     = "logs.${data.aws_region.current.region}.amazonaws.com"
          "kms:EncryptionContext:aws:logs:arn" = "${local.nutrition_partition}:logs:${local.nutrition_region_account}:log-group:/ecs/${local.nutrition_name}"
        } }
      },
      {
        Effect    = "Allow"
        Principal = { Service = "cloudwatch.amazonaws.com" }
        Action    = ["kms:GenerateDataKey*", "kms:Decrypt"]
        Resource  = "*"
        Condition = local.nutrition_alarm_source
      }
    ]
  })
}

resource "aws_sns_topic" "nutrition" {
  count             = local.nutrition_count
  name              = local.nutrition_name
  kms_master_key_id = aws_kms_key.nutrition_operations[0].arn
}

resource "aws_sns_topic_policy" "nutrition" {
  count = local.nutrition_count
  arn   = aws_sns_topic.nutrition[0].arn
  policy = jsonencode({
    Version = "2012-10-17"
    Statement = [{
      Effect    = "Allow"
      Principal = { Service = "cloudwatch.amazonaws.com" }
      Action    = "sns:Publish"
      Resource  = aws_sns_topic.nutrition[0].arn
      Condition = local.nutrition_alarm_source
    }]
  })
}

resource "aws_iam_role" "nutrition_notifications" {
  count = local.nutrition_count
  name  = "${local.nutrition_name}-notifications"
  assume_role_policy = jsonencode({
    Version = "2012-10-17"
    Statement = [{
      Effect    = "Allow"
      Action    = "sts:AssumeRole"
      Principal = { Service = "chatbot.amazonaws.com" }
    }]
  })
}

resource "aws_chatbot_slack_channel_configuration" "nutrition" {
  count                       = local.nutrition_count
  configuration_name          = local.nutrition_name
  iam_role_arn                = aws_iam_role.nutrition_notifications[0].arn
  slack_team_id               = var.nutrition_import.slack_team_id
  slack_channel_id            = var.nutrition_import.slack_channel_id
  sns_topic_arns              = [aws_sns_topic.nutrition[0].arn]
  user_authorization_required = true
  guardrail_policy_arns       = ["${local.nutrition_partition}:iam::aws:policy/ReadOnlyAccess"]
  logging_level               = "NONE"
}

# 配送異常、実行自体の失敗と通知処理の失敗もワークフローの外から監視する。
resource "aws_cloudwatch_metric_alarm" "nutrition" {
  for_each = var.nutrition_import == null ? {} : {
    InvocationsSentToDLQ           = "AWS/Events"
    InvocationsFailedToBeSentToDLQ = "AWS/Events"
    ExecutionsFailed               = "AWS/States"
    ExecutionsTimedOut             = "AWS/States"
    ExecutionsAborted              = "AWS/States"
  }
  alarm_name          = "${local.nutrition_name}-${each.key}"
  namespace           = each.value
  metric_name         = each.key
  statistic           = "Sum"
  comparison_operator = "GreaterThanThreshold"
  threshold           = 0
  period              = 60
  evaluation_periods  = 1
  treat_missing_data  = "notBreaching"
  alarm_actions       = [aws_sns_topic.nutrition[0].arn]
  depends_on          = [aws_sns_topic_policy.nutrition]
  dimensions = each.value == "AWS/Events" ? {
    RuleName = aws_cloudwatch_event_rule.nutrition[0].name
    } : {
    StateMachineArn = aws_sfn_state_machine.nutrition[0].arn
  }
}
