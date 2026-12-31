# 既存の添字と名前を維持する。取込と日次分析の受付は個別に切り替える。
locals {
  nutrition_schedules = var.nutrition_import == null ? [] : [
    {
      name       = local.nutrition_name
      enabled    = var.nutrition_import.enabled
      expression = var.nutrition_import.schedule_expression
      task       = aws_ecs_task_definition.nutrition[0].arn
      container  = local.nutrition_container
      job        = "nutritionImportBatchJob"
    },
    {
      name       = "${local.nutrition_name}-daily"
      enabled    = local.batch_settings.daily_analysis_jobset.enabled
      expression = local.batch_settings.daily_analysis_jobset.expression
      task       = aws_ecs_task_definition.nutrition_export[0].arn
      container  = local.nutrition_export_container
      job        = "dailyAnalysisJobSet"
    },
  ]
}

resource "aws_scheduler_schedule_group" "nutrition" {
  count = local.nutrition_count
  name  = local.nutrition_name
}

resource "aws_iam_role" "nutrition_events" {
  count = local.nutrition_count
  name  = "${local.nutrition_name}-events"
  assume_role_policy = jsonencode({
    Version = "2012-10-17"
    Statement = [{
      Effect    = "Allow"
      Action    = "sts:AssumeRole"
      Principal = { Service = "scheduler.amazonaws.com" }
      Condition = {
        StringEquals = { "aws:SourceAccount" = data.aws_caller_identity.current.account_id }
        ArnEquals    = { "aws:SourceArn" = aws_scheduler_schedule_group.nutrition[0].arn }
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
    Statement = [
      {
        Effect    = "Allow"
        Action    = "ecs:RunTask"
        Resource  = [for schedule in local.nutrition_schedules : schedule.task]
        Condition = { ArnEquals = { "ecs:cluster" = aws_ecs_cluster.main.arn } }
      },
      {
        Effect    = "Allow"
        Action    = "iam:PassRole"
        Resource  = [aws_iam_role.nutrition_execution[0].arn, aws_iam_role.nutrition_task[0].arn, aws_iam_role.nutrition_export[0].arn]
        Condition = { StringEquals = { "iam:PassedToService" = "ecs-tasks.amazonaws.com" } }
      },
      { Effect = "Allow", Action = "sqs:SendMessage", Resource = aws_sqs_queue.nutrition_dlq[0].arn },
    ]
  })
}

resource "aws_sqs_queue" "nutrition_dlq" {
  count                     = local.nutrition_count
  name                      = "${local.nutrition_name}-dlq"
  message_retention_seconds = 1209600
  sqs_managed_sse_enabled   = true
}

resource "aws_scheduler_schedule" "nutrition" {
  count                        = length(local.nutrition_schedules)
  name                         = local.nutrition_schedules[count.index].name
  group_name                   = aws_scheduler_schedule_group.nutrition[0].name
  state                        = local.nutrition_schedules[count.index].enabled ? "ENABLED" : "DISABLED"
  schedule_expression          = local.nutrition_schedules[count.index].expression
  schedule_expression_timezone = "Asia/Tokyo"

  flexible_time_window {
    mode = "OFF"
  }

  target {
    arn      = aws_ecs_cluster.main.arn
    role_arn = aws_iam_role.nutrition_events[0].arn
    ecs_parameters {
      task_definition_arn = local.nutrition_schedules[count.index].task
      launch_type         = "FARGATE"
      task_count          = 1
      network_configuration {
        assign_public_ip = true
        subnets          = aws_subnet.public[*].id
        security_groups  = [aws_security_group.shared_db_client.id, aws_security_group.internal_app_client.id]
      }
    }
    # Scheduler が置換する山括弧を jsonencode で Unicode エスケープしない。
    input = <<-JSON
      {"containerOverrides":[{"name":"${local.nutrition_schedules[count.index].container}","command":[
        "--spring.batch.job.name=${local.nutrition_schedules[count.index].job}",
        "run.id=scheduled",
        "scheduledTime=<aws.scheduler.scheduled-time>"
      ]}]}
    JSON
    dead_letter_config {
      arn = aws_sqs_queue.nutrition_dlq[0].arn
    }
    retry_policy {
      maximum_event_age_in_seconds = 3600
      maximum_retry_attempts       = 2
    }
  }

  depends_on = [
    data.aws_ecr_image.scheduled_batch,
    aws_cloudwatch_metric_alarm.batch,
    aws_iam_role_policy.nutrition_events,
    aws_cloudwatch_metric_alarm.nutrition,
    aws_chatbot_slack_channel_configuration.nutrition,
  ]
}

# RunTask 配送成功後の失敗を MatchedEvents で通知する。停止イベントの本文は転送しない。
resource "aws_cloudwatch_event_rule" "nutrition_failure" {
  count = local.nutrition_count
  name  = "${local.nutrition_name}-failure"
  event_pattern = jsonencode({
    source        = ["aws.ecs"]
    account       = [data.aws_caller_identity.current.account_id]
    "detail-type" = ["ECS Task State Change"]
    detail = {
      clusterArn = [aws_ecs_cluster.main.arn]
      lastStatus = ["STOPPED"]
      taskDefinitionArn = [
        for task in [aws_ecs_task_definition.nutrition[0], aws_ecs_task_definition.nutrition_export[0]] :
        { prefix = "${local.nutrition_partition}:ecs:${local.nutrition_region_account}:task-definition/${task.family}:" }
      ]
      "$or" = [
        { stopCode = [{ "anything-but" = "EssentialContainerExited" }] },
        { containers = { exitCode = [{ numeric = ["<", 0] }, { numeric = [">", 0] }, { exists = false }] } },
      ]
    }
  })
}

locals {
  nutrition_alarm_source = {
    StringEquals = { "aws:SourceAccount" = data.aws_caller_identity.current.account_id }
    ArnLike = { "aws:SourceArn" = [
      for prefix in [local.nutrition_name, local.batch_scheduler_name] :
      "${local.nutrition_partition}:cloudwatch:${local.nutrition_region_account}:alarm:${prefix}-*"
      if prefix == local.nutrition_name || var.batch_alarm_topic_arn == ""
    ] }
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

# 配送失敗と ECS 停止を別のアラームとして食品用 SNS に通知する。
resource "aws_cloudwatch_metric_alarm" "nutrition" {
  for_each = var.nutrition_import == null ? {} : {
    TargetErrorCount                           = "AWS/Scheduler"
    InvocationDroppedCount                     = "AWS/Scheduler"
    InvocationsSentToDeadLetterCount           = "AWS/Scheduler"
    InvocationsFailedToBeSentToDeadLetterCount = "AWS/Scheduler"
    MatchedEvents                              = "AWS/Events"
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
    RuleName = aws_cloudwatch_event_rule.nutrition_failure[0].name
    } : {
    ScheduleGroup = aws_scheduler_schedule_group.nutrition[0].name
  }
}
