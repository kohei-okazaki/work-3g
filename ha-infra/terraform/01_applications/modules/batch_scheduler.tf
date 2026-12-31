# tfvars は時刻と受付状態のみ。起動するクラス・コマンド・権限は固定する。
locals {
  batch_scheduler_name  = "${local.resource_prefix}-batch"
  batch_scheduler_count = var.app_env == "dev" ? 1 : 0
  # 分（間隔指定可）、時、日、月、曜日、年。日または曜日の一方を ? にする。
  cron_month   = "(0?[1-9]|1[0-2]|\\*)"
  cron_weekday = "(MON|TUE|WED|THU|FRI|SAT|SUN)"
  cron_date    = "([1-9]|[12][0-9]|3[01]|L|\\*) ${local.cron_month} \\?"
  cron_week    = "\\? ${local.cron_month} (\\*|[1-7]|${local.cron_weekday}(-${local.cron_weekday})?)"
  batch_cron = join(" ", [
    "^cron\\(([0-5]?[0-9]|\\*)(/([1-9]|[1-5][0-9]))?",
    "([01]?[0-9]|2[0-3]|\\*)",
    "(${local.cron_date}|${local.cron_week})",
    "(\\*|20[0-9]{2})\\)$",
  ])

  ai_analysis_types = {
    ai_health_weekly  = "WEEKLY"
    ai_health_monthly = "MONTHLY"
  }
  batch_jobs = {
    health_check                = { job = "healthCheckBatchJob", expression = "cron(0/5 * * * ? *)", max_age = 240 }
    monthly_health_info_summary = { job = "monthlyHealthInfoSummaryBatchJob", expression = "cron(0 3 1 * ? *)", max_age = 3600 }
    health_info_migrate         = { job = "healthInfoMigrateBatchJob", expression = "cron(30 0 * * ? *)", max_age = 3600 }
    aws_sqs_import              = { job = "awsSqsImportBatchJob", expression = "cron(0/15 * * * ? *)", max_age = 840 }
    data_purge                  = { job = "dataPurgeBatchJob", expression = "cron(0 4 * * ? *)", max_age = 3600 }
    daily_analysis_jobset       = { job = "dailyAnalysisJobSet", expression = "cron(0 2 * * ? *)", max_age = 3600 }
    ai_health_weekly            = { job = "aiHealthAnalysisBatchJob", expression = "cron(0 6 ? * MON *)", max_age = 3600 }
    ai_health_monthly           = { job = "aiHealthAnalysisBatchJob", expression = "cron(0 7 1 * ? *)", max_age = 3600 }
  }
  batch_settings = {
    for key, job in local.batch_jobs : key => merge(job, {
      enabled    = try(var.batch_schedules[key].enabled, false)
      expression = coalesce(try(var.batch_schedules[key].schedule_expression, null), job.expression)
    })
  }
  # 食品構成時の日次だけは既存の nutrition[1] と出力専用権限を使用する。
  standard_schedules = {
    for key, entry in local.batch_settings : key => entry
    if var.app_env == "dev" && (key != "daily_analysis_jobset" || var.nutrition_import == null)
  }
}

# 配布されていないタグを指定した状態では有効化しない。無効化は配布状況に依存しない。
data "aws_ecr_image" "scheduled_batch" {
  count           = anytrue([for job in local.batch_settings : job.enabled]) || try(var.nutrition_import.enabled, false) ? 1 : 0
  repository_name = aws_ecr_repository.batch.name
  image_tag       = var.image_tag
}

resource "aws_scheduler_schedule_group" "batch" {
  count = local.batch_scheduler_count
  name  = local.batch_scheduler_name
}

resource "aws_scheduler_schedule" "batch" {
  for_each                     = local.standard_schedules
  name                         = "${local.batch_scheduler_name}-${replace(each.key, "_", "-")}"
  group_name                   = aws_scheduler_schedule_group.batch[0].name
  state                        = each.value.enabled ? "ENABLED" : "DISABLED"
  schedule_expression          = each.value.expression
  schedule_expression_timezone = "Asia/Tokyo"

  flexible_time_window {
    mode = "OFF"
  }

  target {
    arn      = aws_ecs_cluster.main.arn
    role_arn = aws_iam_role.batch_scheduler[0].arn
    ecs_parameters {
      task_definition_arn = aws_ecs_task_definition.batch.arn
      launch_type         = "FARGATE"
      task_count          = 1
      network_configuration {
        assign_public_ip = true
        subnets          = aws_subnet.public[*].id
        security_groups  = local.batch_security_groups
      }
    }

    # jsonencode の山括弧のエスケープだけを戻し、Scheduler に実行時の置換を任せる。
    input = replace(replace(jsonencode({
      containerOverrides = [{
        name = "BatchContainer"
        command = concat(
          ["--spring.batch.job.name=${each.value.job}"],
          each.key == "daily_analysis_jobset" ? ["--ha-batch.daily.include-nutrition=false", "run.id=scheduled"] :
          contains(keys(local.ai_analysis_types), each.key) ? ["analysisType=${local.ai_analysis_types[each.key]}", "run.id=scheduled"] :
          ["run.id=<aws.scheduler.execution-id>"],
          ["scheduledTime=<aws.scheduler.scheduled-time>"]
        )
      }]
    }), "\\u003c", "<"), "\\u003e", ">")

    dead_letter_config {
      arn = aws_sqs_queue.batch_scheduler_dlq[0].arn
    }
    retry_policy {
      maximum_event_age_in_seconds = each.value.max_age
      maximum_retry_attempts       = 2
    }
  }

  depends_on = [
    data.aws_ecr_image.scheduled_batch,
    aws_iam_role_policy.batch_scheduler,
    aws_cloudwatch_metric_alarm.batch,
    aws_chatbot_slack_channel_configuration.nutrition,
  ]
}

locals {
  batch_security_groups = [
    aws_security_group.shared_db_client.id,
    aws_security_group.internal_app_client.id,
    aws_security_group.batch_client.id,
  ]
  all_batch_schedules = merge(aws_scheduler_schedule.batch, var.nutrition_import == null ? {} : {
    nutrition_import      = aws_scheduler_schedule.nutrition[0]
    daily_analysis_jobset = aws_scheduler_schedule.nutrition[1]
  })
}
