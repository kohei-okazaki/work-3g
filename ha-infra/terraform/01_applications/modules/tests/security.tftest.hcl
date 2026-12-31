mock_provider "aws" {
  alias = "us_east_1"
}

mock_provider "aws" {
  mock_data "aws_availability_zones" {
    defaults = { names = ["ap-northeast-1a", "ap-northeast-1c"] }
  }
  mock_data "aws_region" {
    defaults = { region = "ap-northeast-1" }
  }
  mock_data "aws_partition" {
    defaults = { partition = "aws" }
  }
  mock_data "aws_caller_identity" {
    defaults = { account_id = "123456789012" }
  }
  mock_data "aws_iam_policy_document" {
    defaults = { json = "{\"Version\":\"2012-10-17\",\"Statement\":[]}" }
  }
  mock_resource "aws_iam_role" {
    defaults = { arn = "arn:aws:iam::123456789012:role/example" }
  }
  mock_resource "aws_iam_policy" {
    defaults = { arn = "arn:aws:iam::123456789012:policy/example" }
  }
  mock_resource "aws_service_discovery_service" {
    defaults = { arn = "arn:aws:servicediscovery:ap-northeast-1:123456789012:service/srv-example" }
  }
  mock_resource "aws_ecs_task_definition" {
    defaults = { arn = "arn:aws:ecs:ap-northeast-1:123456789012:task-definition/example:1" }
  }
  mock_resource "aws_db_instance" {
    defaults = { address = "db.example.test", port = 3306 }
  }
  mock_resource "aws_s3_bucket" {
    defaults = { id = "test-app-data", arn = "arn:aws:s3:::test-app-data" }
  }
  mock_resource "aws_cloudwatch_log_group" {
    defaults = { arn = "arn:aws:logs:ap-northeast-1:123456789012:log-group:test" }
  }
  mock_resource "aws_scheduler_schedule_group" {
    defaults = { arn = "arn:aws:scheduler:ap-northeast-1:123456789012:schedule-group/test" }
  }
  mock_resource "aws_scheduler_schedule" {
    defaults = { arn = "arn:aws:scheduler:ap-northeast-1:123456789012:schedule/test/nutrition" }
  }
  mock_resource "aws_ecs_cluster" {
    defaults = { arn = "arn:aws:ecs:ap-northeast-1:123456789012:cluster/test" }
  }
  mock_resource "aws_cloudwatch_event_rule" {
    defaults = { arn = "arn:aws:events:ap-northeast-1:123456789012:rule/test" }
  }
  mock_resource "aws_sns_topic" {
    defaults = { arn = "arn:aws:sns:ap-northeast-1:123456789012:test" }
  }
  mock_resource "aws_sqs_queue" {
    defaults = { arn = "arn:aws:sqs:ap-northeast-1:123456789012:test" }
  }
  mock_resource "aws_kms_key" {
    defaults = { arn = "arn:aws:kms:ap-northeast-1:123456789012:key/00000000-0000-0000-0000-000000000000" }
  }
  mock_resource "aws_ecr_repository" {
    defaults = { repository_url = "registry.example/test" }
  }
  mock_data "aws_ecs_service" {
    defaults = { task_definition = "family:7" }
  }
  mock_data "aws_ecs_task_definition" {
    defaults = {
      container_definitions = <<-JSON
        [
          {"name":"ApiContainer","image":"registry.example/test:dev-api"},
          {"name":"DashboardContainer","image":"registry.example/test:dev-dashboard"},
          {"name":"RootApiContainer","image":"registry.example/test:dev-root-api"},
          {"name":"TrackContainer","image":"registry.example/test:dev-track"}
        ]
      JSON
    }
  }
}

variables {
  https_egress_cidrs = {
    ecs     = ["192.0.2.0/28"]
    java    = []
    bastion = ["203.0.113.0/28"]
  }
  image_tag = "dev-batch"
}

# AWS モック内で新規作成、削除許可の反映、DB 設定後の通常更新、テスト終了時の削除を確認する。
run "bootstrap" {
  command = apply
  variables {
    bootstrap_ecs_services = true
    enable_bastion         = true
  }
  assert {
    condition     = output.nutrition_import == null && length(aws_scheduler_schedule.nutrition) == 0
    error_message = "未設定時は食品用の起動経路を作成しません。"
  }
  assert {
    condition = (
      length(output.batch_schedules) == 8 &&
      alltrue([for entry in output.batch_schedules : !entry.enabled && entry.timezone == "Asia/Tokyo"]) &&
      output.batch_schedules.health_check.schedule_expression == "cron(0/5 * * * ? *)" &&
      output.batch_schedules.monthly_health_info_summary.schedule_expression == "cron(0 3 1 * ? *)" &&
      output.batch_schedules.health_info_migrate.schedule_expression == "cron(30 0 * * ? *)" &&
      output.batch_schedules.aws_sqs_import.schedule_expression == "cron(0/15 * * * ? *)" &&
      output.batch_schedules.data_purge.schedule_expression == "cron(0 4 * * ? *)" &&
      output.batch_schedules.daily_analysis_jobset.schedule_expression == "cron(0 2 * * ? *)" &&
      output.batch_schedules.ai_health_weekly.schedule_expression == "cron(0 6 ? * MON *)" &&
      output.batch_schedules.ai_health_monthly.schedule_expression == "cron(0 7 1 * ? *)" &&
      length(aws_iam_role_policy.bedrock) == 0 && length(aws_budgets_budget.bedrock) == 0 &&
      length(aws_cloudwatch_metric_alarm.bedrock) == 0 && length(aws_cloudwatch_metric_alarm.bedrock_cost) == 0 &&
      length(local.ai_health_environment) == 0 &&
      length(data.aws_ecr_image.scheduled_batch) == 0 && length(aws_cloudwatch_metric_alarm.batch) == 0
    )
    error_message = "初回は8件を既定時刻で停止し、推論権限や予算、ECR の参照や通知費用を生じさせません。"
  }
  assert {
    condition = (
      length(aws_instance.bastion) == 1 && output.bastion_instance_id != null &&
      !aws_s3_bucket.app_data.force_destroy && output.analytics_inputs.source_kms_key_arn == aws_kms_key.app_data.arn
    )
    error_message = "初期設定用の踏み台と共用 S3 を作成し、今回の鍵を分析基盤へ渡してください。"
  }
  assert {
    condition = alltrue([
      for service in [aws_ecs_service.api, aws_ecs_service.dashboard, aws_ecs_service.root_api, aws_ecs_service.track] :
      service.desired_count == 0
    ])
    error_message = "新規作成時は Fargate タスクを起動しません。"
  }
  assert {
    condition     = length(data.aws_ecs_service.deployed) == 0 && local.api_image_uri == "registry.example/test:dev"
    error_message = "初回は既存サービスを参照しません。"
  }
  assert {
    condition = (
      length(data.aws_route53_zone.public) == 0 && length(aws_route53_record.validation) == 0 &&
      length(aws_acm_certificate.alb) == 0 && length(aws_acm_certificate.cloudfront) == 0 &&
      output.alb_certificate_arn == null && output.cloudfront_certificate_arn == null
    )
    error_message = "既存の入力だけでは公開証明書の作成や DNS の変更を行いません。"
  }
}

run "secure_defaults" {
  command = apply
  variables {
    enable_bastion           = true
    allow_dev_bucket_cleanup = true
  }
  assert {
    condition     = aws_s3_bucket.app_data.force_destroy
    error_message = "削除を許可した設定が共用 S3 に反映されていません。"
  }
  assert {
    condition = alltrue([
      for repo in [
        aws_ecr_repository.api, aws_ecr_repository.dashboard, aws_ecr_repository.batch,
        aws_ecr_repository.root_api, aws_ecr_repository.track
      ] : repo.image_tag_mutability == "IMMUTABLE" && repo.image_scanning_configuration[0].scan_on_push
    ])
    error_message = "全リポジトリで push 時の検査とタグの上書き禁止が必要です。"
  }

  assert {
    condition = (
      alltrue([for subnet in aws_subnet.public : !subnet.map_public_ip_on_launch]) &&
      aws_instance.bastion[0].associate_public_ip_address && aws_instance.bastion[0].root_block_device[0].encrypted &&
      aws_instance.bastion[0].root_block_device[0].delete_on_termination &&
      aws_db_instance.database.storage_encrypted
    )
    error_message = "自動 IP 付与を止め、踏み台と DB を暗号化してください。"
  }

  assert {
    condition = (
      !aws_db_instance.database.publicly_accessible &&
      aws_db_instance.database.vpc_security_group_ids == toset([aws_security_group.db.id]) &&
      aws_db_instance.database.db_subnet_group_name == aws_db_subnet_group.database.name &&
      aws_db_subnet_group.database.subnet_ids == toset(aws_subnet.private_db[*].id) &&
      alltrue([for source, rule in {
        app     = aws_security_group_rule.db_from_app
        bastion = aws_security_group_rule.db_from_bastion[0]
        } : rule.type == "ingress" && rule.security_group_id == aws_security_group.db.id &&
        rule.source_security_group_id == (source == "app" ? aws_security_group.shared_db_client.id : aws_security_group.bastion[0].id) &&
        rule.protocol == "tcp" && rule.from_port == 3306 && rule.to_port == 3306
      ])
    )
    error_message = "非公開 RDS の MySQL 受信はアプリ用 SG と有効な踏み台の SG に限定してください。"
  }

  assert {
    condition = (
      alltrue([for name, env in {
        dashboard = one(jsondecode(aws_ecs_task_definition.dashboard.container_definitions)).environment
        api       = one(jsondecode(aws_ecs_task_definition.api.container_definitions)).environment
        root_api  = one(jsondecode(aws_ecs_task_definition.root_api.container_definitions)).environment
        batch     = one(jsondecode(aws_ecs_task_definition.batch.container_definitions)).environment
        } : one([for e in env : e.value if e.name == "SPRING_DATASOURCE_URL"]) == "jdbc:mysql://db.example.test:3306/work3g?sslMode=REQUIRED&serverTimezone=Asia/Tokyo" &&
        one([for e in env : e.value if e.name == "SPRING_FLYWAY_ENABLED"]) == tostring(name == "dashboard") &&
        !anytrue([for e in env : contains(["SPRING_FLYWAY_URL", "SPRING_FLYWAY_USER", "SPRING_FLYWAY_PASSWORD"], e.name)])
      ]) &&
      alltrue([for cmd in [output.db_connect_command, output.db_create_database_command] :
        startswith(cmd, "mysql --ssl-mode=REQUIRED -h db.example.test -P 3306 ")
      ])
    )
    error_message = "4 タスクと運用 CLI で RDS の TLS を必須にし、Dashboard のみ同じ接続設定で Flyway を有効にしてください。"
  }

  assert {
    condition = (
      aws_kms_key.app_data.enable_key_rotation &&
      one(aws_s3_bucket_server_side_encryption_configuration.app_data.rule).apply_server_side_encryption_by_default[0].kms_master_key_id == aws_kms_key.app_data.arn &&
      alltrue([for p in [aws_iam_role_policy.batch_task_aws_access_policy, aws_iam_role_policy.root_api_task_aws_access_policy] :
        contains(jsondecode(p.policy).Statement, jsondecode(jsonencode(local.app_data_key_access)))
      ])
    )
    error_message = "共用 S3 の鍵と利用ロールの権限を確認してください。"
  }
}

run "deployed_images" {
  command = apply
  variables {
    dashboard_desired_count    = 1
    api_desired_count          = 1
    allow_dev_bucket_cleanup   = true
    track_django_allowed_hosts = "other.example.test,ha-track.healthinfo-app-dev.local"
  }
  assert {
    condition = (
      length(aws_instance.bastion) == 0 && output.bastion_instance_id == null && output.bastion_ssm_command == null &&
      length(aws_security_group_rule.db_from_bastion) == 0 &&
      aws_ecs_service.dashboard.desired_count == 1 && aws_ecs_service.api.desired_count == 1 &&
      aws_ecs_service.root_api.desired_count == 0 && aws_ecs_service.track.desired_count == 0 &&
      output.analytics_inputs.source_kms_key_arn == run.bootstrap.analytics_inputs.source_kms_key_arn
    )
    error_message = "初期設定後は踏み台を解放し、指定したサービスだけ起動して共用 S3 の鍵を維持してください。"
  }
  assert {
    condition     = one([for e in one(jsondecode(aws_ecs_task_definition.track.container_definitions)).environment : e.value if e.name == "DJANGO_ALLOWED_HOSTS"]) == var.track_django_allowed_hosts
    error_message = "Cloud Map 名を含む明示的な許可リストを Track に引き渡してください。"
  }
  assert {
    condition = (
      local.api_image_uri == "registry.example/test:dev-api" &&
      local.dashboard_image_uri == "registry.example/test:dev-dashboard" &&
      local.root_api_image_uri == "registry.example/test:dev-root-api" &&
      local.track_image_uri == "registry.example/test:dev-track" &&
      local.batch_image_uri == "registry.example/test:dev-batch"
    )
    error_message = "常駐サービスの配布済みタグと Batch の指定タグを維持してください。"
  }
}

run "reject_missing_track_internal_host" {
  command = plan
  variables {
    track_django_allowed_hosts = "other.example.test"
  }
  expect_failures = [var.track_django_allowed_hosts]
}

run "reject_unrestricted_track_hosts" {
  command = plan
  variables {
    track_django_allowed_hosts = "ha-track.healthinfo-app-dev.local,*"
  }
  expect_failures = [var.track_django_allowed_hosts]
}

run "reject_other_repository" {
  command = plan
  override_data {
    target = data.aws_ecs_task_definition.deployed["ha-api"]
    values = {
      container_definitions = "[{\"name\":\"ApiContainer\",\"image\":\"registry.example/other:dev\"}]"
    }
  }
  plan_options {
    target = [aws_ecs_task_definition.api]
  }
  expect_failures = [aws_ecs_task_definition.api]
}

run "reject_running_bootstrap" {
  command = plan
  variables {
    bootstrap_ecs_services = true
    api_desired_count      = 1
  }
  plan_options {
    target = [data.aws_ecs_service.deployed]
  }
  expect_failures = [var.bootstrap_ecs_services]
}

run "prepare_nutrition" {
  command = apply
  variables {
    nutrition_import = { upload_role_name = "uploader", slack_team_id = "T01234567", slack_channel_id = "C01234567" }
  }
  assert {
    condition = (
      length(aws_scheduler_schedule.nutrition) == 2 &&
      alltrue([for schedule in aws_scheduler_schedule.nutrition : schedule.state == "DISABLED"]) &&
      length(aws_iam_role_policy.nutrition_upload) == 0 &&
      aws_s3_bucket_notification.eventbridge.eventbridge &&
      output.analytics_inputs.source_bucket_name == aws_s3_bucket.app_data.id &&
      contains([for rule in aws_s3_bucket_lifecycle_configuration.athena_results.rule : rule.id], "expire-healthinfo-athena-results")
    )
    error_message = "共用通知と Athena の期限を保ち、通知の準備中は起動しません。"
  }
}

run "enable_nutrition" {
  command = apply
  override_resource {
    target = aws_iam_role.nutrition_export[0]
    values = { arn = "arn:aws:iam::123456789012:role/nutrition-export" }
  }
  override_resource {
    target = aws_ecs_task_definition.nutrition_export[0]
    values = { arn = "arn:aws:ecs:ap-northeast-1:123456789012:task-definition/nutrition-export:1" }
  }
  variables {
    nutrition_import = { upload_role_name = "uploader", slack_team_id = "T01234567", slack_channel_id = "C01234567", enabled = true }
    # 既存の03時運用を継続する移行設定。取込の enabled と日次受付は独立。
    batch_schedules = { daily_analysis_jobset = { enabled = true, schedule_expression = "cron(0 3 * * ? *)" } }
  }
  assert {
    condition = (
      length(aws_scheduler_schedule.nutrition) == 2 &&
      alltrue([for schedule in aws_scheduler_schedule.nutrition : schedule.state == "ENABLED"]) &&
      aws_scheduler_schedule.nutrition[1].schedule_expression == "cron(0 3 * * ? *)" &&
      aws_scheduler_schedule.nutrition[1].target[0].ecs_parameters[0].task_definition_arn == aws_ecs_task_definition.nutrition_export[0].arn &&
      aws_scheduler_schedule.nutrition[0].schedule_expression == "cron(0 1 * * ? *)" &&
      aws_scheduler_schedule.nutrition[0].schedule_expression_timezone == "Asia/Tokyo" &&
      aws_scheduler_schedule.nutrition[0].flexible_time_window[0].mode == "OFF" &&
      aws_scheduler_schedule.nutrition[0].target[0].arn == aws_ecs_cluster.main.arn &&
      aws_scheduler_schedule.nutrition[0].target[0].ecs_parameters[0].task_definition_arn == aws_ecs_task_definition.nutrition[0].arn &&
      aws_scheduler_schedule.nutrition[0].target[0].retry_policy[0].maximum_retry_attempts == 2 &&
      aws_scheduler_schedule.nutrition[0].target[0].dead_letter_config[0].arn == aws_sqs_queue.nutrition_dlq[0].arn &&
      aws_cloudwatch_log_group.nutrition[0].kms_key_id == aws_kms_key.nutrition_operations[0].arn &&
      aws_cloudwatch_metric_alarm.nutrition["MatchedEvents"].dimensions.RuleName == aws_cloudwatch_event_rule.nutrition_failure[0].name &&
      aws_cloudwatch_metric_alarm.nutrition["InvocationDroppedCount"].dimensions.ScheduleGroup == aws_scheduler_schedule_group.nutrition[0].name &&
      aws_chatbot_slack_channel_configuration.nutrition[0].sns_topic_arns == toset([aws_sns_topic.nutrition[0].arn]) &&
      length(aws_cloudwatch_metric_alarm.nutrition) == 5 &&
      alltrue([for alarm in aws_cloudwatch_metric_alarm.nutrition : contains(alarm.alarm_actions, aws_sns_topic.nutrition[0].arn)])
    )
    error_message = "食品専用の起動・再試行・DLQ・通知を設定し、入出力をログから除外してください。"
  }
  assert {
    condition = (
      aws_iam_role_policy.nutrition_upload[0].role == "uploader" &&
      length(aws_iam_role_policy.protect_nutrition) == 2 &&
      aws_sqs_queue.nutrition_dlq[0].sqs_managed_sse_enabled &&
      aws_sqs_queue.nutrition_dlq[0].message_retention_seconds == 1209600 &&
      alltrue([for rule in aws_s3_bucket_lifecycle_configuration.athena_results.rule :
        length(rule.noncurrent_version_expiration) == 0 &&
        (rule.id == "expire-healthinfo-athena-results" ? one(rule.expiration).days == var.athena_result_expiration_days :
        length(rule.expiration) == 0)
      ]) &&
      length([for rule in aws_s3_bucket_lifecycle_configuration.athena_results.rule : rule if startswith(rule.id, "nutrition-")]) == 1
    )
    error_message = "配置担当と既存アプリの権限、配送失敗の保存先、原本の保存期限を確認してください。"
  }
  assert {
    condition = (
      one(jsondecode(aws_ecs_task_definition.nutrition[0].container_definitions)).image == "registry.example/test:dev-batch" &&
      one([for e in one(jsondecode(aws_ecs_task_definition.nutrition[0].container_definitions)).environment : e.value if e.name == "AWS_S3_BACKET"]) == aws_s3_bucket.app_data.id &&
      one([for e in one(jsondecode(aws_ecs_task_definition.nutrition_export[0].container_definitions)).environment : e.value if e.name == "AWS_S3_BACKET"]) == aws_s3_bucket.app_data.id &&
      one(one(jsondecode(aws_ecs_task_definition.nutrition[0].container_definitions)).secrets).name == "SPRING_DATASOURCE_PASSWORD"
    )
    error_message = "配布済み Batch と許可バケットを使い、Track の署名鍵を渡さないでください。"
  }
  assert {
    condition = (
      aws_iam_role_policy_attachment.nutrition_export[0].role == aws_iam_role.nutrition_export[0].name &&
      aws_iam_role_policy_attachment.nutrition_export[0].policy_arn == aws_iam_policy.nutrition_export[0].arn &&
      aws_iam_role.nutrition_export[0].name != aws_iam_role.nutrition_task[0].name &&
      aws_ecs_task_definition.nutrition_export[0].task_role_arn == aws_iam_role.nutrition_export[0].arn &&
      one(jsondecode(aws_ecs_task_definition.nutrition_export[0].container_definitions)).image == "registry.example/test:dev-batch" &&
      one(jsondecode(aws_ecs_task_definition.nutrition_export[0].container_definitions)).name == "NutritionExportContainer" &&
      one(one(jsondecode(aws_ecs_task_definition.nutrition_export[0].container_definitions)).secrets).name == "SPRING_DATASOURCE_PASSWORD" &&
      aws_iam_role_policy.daily_analysis[0].role == aws_iam_role.nutrition_export[0].id &&
      aws_ecs_task_definition.nutrition[0].task_role_arn == aws_iam_role.nutrition_task[0].arn
    )
    error_message = "定時取込と日次分析には同じ配布イメージと別のタスクロールが必要です。"
  }
}

run "pause_nutrition" {
  command = apply
  variables {
    nutrition_import = { upload_role_name = "uploader", slack_team_id = "T01234567", slack_channel_id = "C01234567", enabled = false }
  }
  assert {
    condition = (
      length(aws_scheduler_schedule.nutrition) == 2 &&
      alltrue([for schedule in aws_scheduler_schedule.nutrition : schedule.state == "DISABLED"]) &&
      length(aws_iam_role_policy.nutrition_upload) == 0 &&
      output.nutrition_import.dlq_url == run.enable_nutrition.nutrition_import.dlq_url &&
      output.nutrition_import.schedule_arn == run.enable_nutrition.nutrition_import.schedule_arn &&
      output.analytics_inputs == run.bootstrap.analytics_inputs
    )
    error_message = "受付停止では復旧先、既存の分析基盤への受渡しを維持してください。"
  }
}

run "reject_nutrition_placeholder_image" {
  command = plan
  variables {
    image_tag        = "dev"
    nutrition_import = { upload_role_name = "uploader", slack_team_id = "T01234567", slack_channel_id = "C01234567", enabled = true }
  }
  expect_failures = [var.nutrition_import]
}

run "enable_one_batch" {
  command = apply
  variables {
    batch_alarm_topic_arn = "arn:aws:sns:ap-northeast-1:123456789012:operations"
    batch_schedules = {
      health_check = { enabled = true, schedule_expression = "cron(0/10 * * * ? *)" }
    }
  }
  assert {
    condition = (
      [for key, schedule in output.batch_schedules : key if schedule.enabled] == ["health_check"] &&
      output.batch_schedules.health_check.schedule_expression == "cron(0/10 * * * ? *)" &&
      output.batch_schedules.aws_sqs_import.schedule_expression == run.bootstrap.batch_schedules.aws_sqs_import.schedule_expression &&
      output.batch_monitoring.topic_arn == var.batch_alarm_topic_arn &&
      length(aws_cloudwatch_metric_alarm.batch) == 4 &&
      aws_cloudwatch_metric_alarm.batch["MatchedEvents"].dimensions.RuleName == aws_cloudwatch_event_rule.batch_failure[0].name &&
      aws_cloudwatch_metric_alarm.batch["ApproximateNumberOfMessagesVisible"].dimensions.QueueName == aws_sqs_queue.batch_scheduler_dlq[0].name &&
      aws_cloudwatch_metric_alarm.batch["RuntimeExceeded"].namespace == one(aws_cloudwatch_log_metric_filter.batch_runtime["batch"].metric_transformation).namespace &&
      length(data.aws_ecr_image.scheduled_batch) == 1
    )
    error_message = "対象ジョブだけの設定変更と監視・イメージ照合を確認してください。"
  }
  assert {
    condition = alltrue([for key, schedule in aws_scheduler_schedule.batch : (
      schedule.flexible_time_window[0].mode == "OFF" &&
      schedule.target[0].arn == aws_ecs_cluster.main.arn &&
      schedule.target[0].ecs_parameters[0].task_definition_arn == aws_ecs_task_definition.batch.arn &&
      schedule.target[0].ecs_parameters[0].launch_type == "FARGATE" &&
      schedule.target[0].ecs_parameters[0].task_count == 1 &&
      schedule.target[0].ecs_parameters[0].network_configuration[0].assign_public_ip &&
      schedule.target[0].ecs_parameters[0].network_configuration[0].subnets == toset(aws_subnet.public[*].id) &&
      schedule.target[0].ecs_parameters[0].network_configuration[0].security_groups == toset([
        aws_security_group.shared_db_client.id, aws_security_group.internal_app_client.id, aws_security_group.batch_client.id
      ]) &&
      schedule.target[0].dead_letter_config[0].arn == aws_sqs_queue.batch_scheduler_dlq[0].arn &&
      schedule.target[0].retry_policy[0].maximum_retry_attempts == 2 &&
      schedule.target[0].retry_policy[0].maximum_event_age_in_seconds == lookup({ health_check = 240, aws_sqs_import = 840 }, key, 3600) &&
      strcontains(schedule.target[0].input, "<aws.scheduler.scheduled-time>") &&
      one(jsondecode(schedule.target[0].input).containerOverrides).name == "BatchContainer" &&
      tolist(one(jsondecode(schedule.target[0].input).containerOverrides).command) == tolist(concat(
        ["--spring.batch.job.name=${local.batch_jobs[key].job}"],
        key == "daily_analysis_jobset" ? ["--ha-batch.daily.include-nutrition=false", "run.id=scheduled"] :
        key == "ai_health_weekly" ? ["analysisType=WEEKLY", "run.id=scheduled"] :
        key == "ai_health_monthly" ? ["analysisType=MONTHLY", "run.id=scheduled"] : ["run.id=<aws.scheduler.execution-id>"],
        ["scheduledTime=<aws.scheduler.scheduled-time>"]
      ))
    )])
    error_message = "通常バッチのネットワーク、配送制御と固定コマンドを確認してください。"
  }
  assert {
    condition = (
      one(jsondecode(aws_iam_role.batch_scheduler[0].assume_role_policy).Statement).Principal.Service == "scheduler.amazonaws.com" &&
      one(jsondecode(aws_iam_role.batch_scheduler[0].assume_role_policy).Statement).Condition.ArnEquals["aws:SourceArn"] == aws_scheduler_schedule_group.batch[0].arn &&
      one(jsondecode(aws_iam_role.batch_scheduler[0].assume_role_policy).Statement).Condition.StringEquals["aws:SourceAccount"] == "123456789012" &&
      [for grant in jsondecode(aws_iam_role_policy.batch_scheduler[0].policy).Statement : grant.Action] == ["ecs:RunTask", "iam:PassRole", "sqs:SendMessage"] &&
      jsondecode(aws_iam_role_policy.batch_scheduler[0].policy).Statement[0].Resource == aws_ecs_task_definition.batch.arn &&
      jsondecode(aws_iam_role_policy.batch_scheduler[0].policy).Statement[0].Condition.ArnEquals["ecs:cluster"] == aws_ecs_cluster.main.arn &&
      jsondecode(aws_iam_role_policy.batch_scheduler[0].policy).Statement[1].Resource == [aws_iam_role.batch_task_execution_role.arn, aws_iam_role.batch_task_role.arn] &&
      jsondecode(aws_iam_role_policy.batch_scheduler[0].policy).Statement[1].Condition.StringEquals["iam:PassedToService"] == "ecs-tasks.amazonaws.com" &&
      jsondecode(aws_iam_role_policy.batch_scheduler[0].policy).Statement[2].Resource == aws_sqs_queue.batch_scheduler_dlq[0].arn
    )
    error_message = "通常起動用の信頼条件と権限を ECS、ロール2件、DLQ に限定してください。"
  }
}

run "pause_all_batches" {
  command = apply
  variables {
    batch_alarm_topic_arn = "arn:aws:sns:ap-northeast-1:123456789012:operations"
    batch_schedules = {
      health_check = { enabled = false, schedule_expression = "cron(0/10 * * * ? *)" }
    }
  }
  assert {
    condition = alltrue([for key, schedule in output.batch_schedules :
      !schedule.enabled && schedule.arn == run.enable_one_batch.batch_schedules[key].arn
    ]) && output.batch_run_command == run.enable_one_batch.batch_run_command
    error_message = "無効化しても Scheduler の ARN と手動コマンドを維持してください。"
  }
}

run "enable_all_batches" {
  command = apply
  variables {
    nutrition_import = {
      upload_role_name = "uploader", slack_team_id = "T01234567", slack_channel_id = "C01234567",
      enabled          = true, schedule_expression = "cron(10 1 * * ? *)"
    }
    ai_health = { enabled = true, stub = true }
    batch_schedules = { for key in [
      "health_check", "monthly_health_info_summary", "health_info_migrate", "aws_sqs_import", "data_purge", "daily_analysis_jobset",
      "ai_health_weekly", "ai_health_monthly"
    ] : key => { enabled = true } }
  }
  assert {
    condition = (
      length(aws_scheduler_schedule.batch) == 7 && length(aws_scheduler_schedule.nutrition) == 2 &&
      length(output.batch_schedules) == 9 && alltrue([for schedule in output.batch_schedules : schedule.enabled]) &&
      length(aws_iam_role_policy.bedrock) == 0 && length(aws_cloudwatch_metric_alarm.bedrock) == 0 &&
      jsondecode(one(local.ai_health_environment).value).aws.bedrock.stubflag &&
      alltrue([for definition in values(local.nutrition_definition) :
        !contains([for item in definition.environment : item.name], "SPRING_APPLICATION_JSON")
      ]) &&
      output.batch_schedules.nutrition_import.schedule_expression == "cron(10 1 * * ? *)" &&
      output.batch_schedules.daily_analysis_jobset.schedule_expression == "cron(0 2 * * ? *)" &&
      output.batch_schedules.daily_analysis_jobset.arn == output.nutrition_import.daily_schedule_arn &&
      output.batch_monitoring.topic_arn == aws_sns_topic.nutrition[0].arn &&
      length(aws_cloudwatch_log_metric_filter.batch_runtime) == 2
    )
    error_message = "取込だけの時刻変更、食品構成時の日次一重化と全9件の受付、スタブの権限を確認してください。"
  }
}

run "keep_only_import" {
  command = apply
  variables {
    nutrition_import = { upload_role_name = "uploader", slack_team_id = "T01234567", slack_channel_id = "C01234567", enabled = true }
  }
  assert {
    condition = (
      [for key, schedule in output.batch_schedules : key if schedule.enabled] == ["nutrition_import"] &&
      output.nutrition_import.daily_schedule_arn == run.enable_all_batches.nutrition_import.daily_schedule_arn
    )
    error_message = "日次受付の変更で取込を止めたり日次を再作成したりしないでください。"
  }
}

run "daily_without_import" {
  command = apply
  variables {
    nutrition_import = { upload_role_name = "uploader", slack_team_id = "T01234567", slack_channel_id = "C01234567", enabled = false }
    batch_schedules  = { daily_analysis_jobset = { enabled = true, schedule_expression = "cron(15 2 ? * MON-FRI *)" } }
  }
  assert {
    condition = (
      [for key, schedule in output.batch_schedules : key if schedule.enabled] == ["daily_analysis_jobset"] &&
      output.batch_schedules.daily_analysis_jobset.schedule_expression == "cron(15 2 ? * MON-FRI *)" &&
      output.batch_schedules.daily_analysis_jobset.task_definition_arn == aws_ecs_task_definition.nutrition_export[0].arn &&
      length(aws_iam_role_policy.nutrition_upload) == 0 &&
      length(aws_scheduler_schedule.batch) == 7
    )
    error_message = "取込と配置を止めたまま、食品を含む日次だけを指定時刻に起動できる必要があります。"
  }
}

run "reject_missing_batch_notification" {
  command = plan
  variables {
    batch_schedules = { health_check = { enabled = true } }
  }
  expect_failures = [var.batch_schedules]
}

run "reject_file_registration" {
  command = plan
  variables {
    batch_schedules = { health_info_file_regist = {} }
  }
  expect_failures = [var.batch_schedules]
}

run "reject_bad_time" {
  command = plan
  variables {
    batch_schedules = { data_purge = { schedule_expression = "cron(61 25 * * ? *)" } }
  }
  expect_failures = [var.batch_schedules]
}

run "reject_unprepared_batch" {
  command = plan
  variables {
    bootstrap_ecs_services = true
    batch_alarm_topic_arn  = "arn:aws:sns:ap-northeast-1:123456789012:operations"
    batch_schedules        = { data_purge = { enabled = true } }
  }
  expect_failures = [var.batch_schedules]
}

run "enable_weekly_analysis" {
  command = apply
  variables {
    batch_alarm_topic_arn = "arn:aws:sns:ap-northeast-1:123456789012:operations"
    batch_schedules = {
      ai_health_weekly = { enabled = true, schedule_expression = "cron(15 6 ? * MON *)" }
    }
    ai_health = {
      enabled             = true
      log_retention_days  = 7
      max_attempts        = 2
      daily_limit         = 80
      batch_limit         = 40
      max_input_tokens    = 4000
      monthly_budget_usd  = 8
      budget_emails       = ["operations@example.test"]
      actual_percentages  = [60, 95]
      forecast_percentage = 90
      input_bound         = { model_id = "jp.amazon.nova-2-lite-v1:0", prompt_version = "advice-v1", overhead_tokens = 77 }
      price = {
        model_id   = "jp.amazon.nova-2-lite-v1:0", version = "fixture", valid_from = "2026-12-01T00:00:00"
        input_rate = 0.396, output_rate = 3.311
      }
    }
  }
  assert {
    condition = (
      [for key, entry in output.batch_schedules : key if entry.enabled] == ["ai_health_weekly"] &&
      output.batch_schedules.ai_health_weekly.schedule_expression == "cron(15 6 ? * MON *)" &&
      output.batch_schedules.ai_health_weekly.task_definition_arn == aws_ecs_task_definition.batch.arn &&
      one(jsondecode(aws_scheduler_schedule.batch["ai_health_weekly"].target[0].input).containerOverrides).command == [
        "--spring.batch.job.name=aiHealthAnalysisBatchJob", "analysisType=WEEKLY", "run.id=scheduled", "scheduledTime=<aws.scheduler.scheduled-time>"
      ]
    )
    error_message = "週次だけを共通 Job に直接配送し、予定時刻のプレースホルダーを保持してください。"
  }
  assert {
    condition = (
      toset(keys(aws_iam_role_policy.bedrock)) == toset(["batch", "dashboard"]) &&
      aws_iam_role_policy.bedrock["batch"].role == aws_iam_role.batch_task_role.id &&
      aws_iam_role_policy.bedrock["dashboard"].role == aws_iam_role.dashboard_task_role.id &&
      alltrue([for policy in aws_iam_role_policy.bedrock : jsondecode(policy.policy).Statement == [
        {
          Effect   = "Allow", Action = "bedrock:InvokeModel"
          Resource = ["arn:aws:bedrock:ap-northeast-1:123456789012:project/default", "arn:aws:bedrock:ap-northeast-1:123456789012:inference-profile/jp.amazon.nova-2-lite-v1:0"]
        },
        {
          Effect    = "Allow", Action = "bedrock:InvokeModel"
          Resource  = ["arn:aws:bedrock:ap-northeast-1::foundation-model/amazon.nova-2-lite-v1:0", "arn:aws:bedrock:ap-northeast-3::foundation-model/amazon.nova-2-lite-v1:0"]
          Condition = { ArnEquals = { "bedrock:InferenceProfileArn" = "arn:aws:bedrock:ap-northeast-1:123456789012:inference-profile/jp.amazon.nova-2-lite-v1:0" } }
        }
      ]])
    )
    error_message = "通常 Batch と Dashboard のタスクロールだけに国内プロファイル経由の InvokeModel を許可してください。"
  }
  assert {
    condition = (
      alltrue([for task in [aws_ecs_task_definition.batch, aws_ecs_task_definition.dashboard] :
        one([for entry in one(jsondecode(task.container_definitions)).environment : entry.value if entry.name == "SPRING_APPLICATION_JSON"]) == one(local.ai_health_environment).value
      ]) &&
      !strcontains(aws_ecs_task_definition.api.container_definitions, "SPRING_APPLICATION_JSON") &&
      !strcontains(aws_ecs_task_definition.root_api.container_definitions, "SPRING_APPLICATION_JSON") &&
      jsondecode(one(local.ai_health_environment).value).aws.region == "ap-northeast-1" &&
      jsondecode(one(local.ai_health_environment).value).aws.bedrock.enabled &&
      !jsondecode(one(local.ai_health_environment).value).aws.bedrock.stubflag &&
      jsondecode(one(local.ai_health_environment).value).aws.bedrock.max-attempts == 2 &&
      jsondecode(one(local.ai_health_environment).value).ai-health.usage.max-input-tokens == 4000 &&
      jsondecode(one(local.ai_health_environment).value).ai-health.usage.batch-limit == 40 &&
      jsondecode(one(local.ai_health_environment).value).ai-health.usage.daily-limit == 80 &&
      jsondecode(one(local.ai_health_environment).value).ai-health.usage.monthly-budget-usd == 8 &&
      jsondecode(one(local.ai_health_environment).value).ai-health.input-bound.overhead-tokens == 77 &&
      one(jsondecode(one(local.ai_health_environment).value).ai-health.usage.prices).output-rate == 3.311 &&
      !strcontains(one(local.ai_health_environment).value, "example.test") &&
      aws_cloudwatch_log_group.dashboard.retention_in_days == 7 && aws_cloudwatch_log_group.batch.retention_in_days == 7 &&
      aws_cloudwatch_log_group.api.retention_in_days == 1
    )
    error_message = "両入口に同じ接続設定・上限・入力上界と単価を渡し、通知先を含めないでください。"
  }
  assert {
    condition = (
      length(aws_cloudwatch_metric_alarm.bedrock) == 4 &&
      alltrue([for alarm in aws_cloudwatch_metric_alarm.bedrock :
        alarm.namespace == "AWS/Bedrock" && alarm.dimensions.ModelId == var.ai_health.model_id &&
        one(alarm.alarm_actions) == var.batch_alarm_topic_arn
      ]) &&
      aws_cloudwatch_metric_alarm.bedrock_cost[0].threshold == 0.8 &&
      toset([for q in aws_cloudwatch_metric_alarm.bedrock_cost[0].metric_query : one(q.metric).metric_name if !q.return_data]) ==
      toset(["InputTokenCount", "OutputTokenCount", "Invocations"]) &&
      length(aws_budgets_budget.bedrock) == 1 &&
      one(aws_budgets_budget.bedrock[0].cost_filter).name == "Service" &&
      one(one(aws_budgets_budget.bedrock[0].cost_filter).values) == "Amazon Bedrock" &&
      aws_budgets_budget.bedrock[0].limit_amount == "8" &&
      toset([for n in aws_budgets_budget.bedrock[0].notification : "${n.notification_type}-${n.threshold}"]) ==
      toset(["ACTUAL-60", "ACTUAL-95", "FORECASTED-90"])
    )
    error_message = "エラー・遅延・概算費用と月次の実績・予測通知を照合してください。"
  }
}

run "only_monthly_analysis" {
  command = apply
  variables {
    batch_alarm_topic_arn = "arn:aws:sns:ap-northeast-1:123456789012:operations"
    ai_health             = { enabled = true, stub = true }
    batch_schedules       = { ai_health_monthly = { enabled = true, schedule_expression = "cron(30 7 1 * ? *)" } }
  }
  assert {
    condition = (
      [for key, entry in output.batch_schedules : key if entry.enabled] == ["ai_health_monthly"] &&
      output.batch_schedules.ai_health_monthly.schedule_expression == "cron(30 7 1 * ? *)" &&
      output.batch_schedules.ai_health_weekly.arn == run.enable_weekly_analysis.batch_schedules.ai_health_weekly.arn &&
      one(jsondecode(aws_scheduler_schedule.batch["ai_health_monthly"].target[0].input).containerOverrides).command == [
        "--spring.batch.job.name=aiHealthAnalysisBatchJob", "analysisType=MONTHLY", "run.id=scheduled", "scheduledTime=<aws.scheduler.scheduled-time>"
      ] &&
      length(aws_iam_role_policy.bedrock) == 0 && length(aws_cloudwatch_metric_alarm.bedrock_cost) == 0
    )
    error_message = "週次を止めたまま月次を独立して起動し、スタブ時は推論権限を撤去してください。"
  }
}

run "manual_only_direct_tokyo" {
  command = apply
  variables {
    nutrition_import = { upload_role_name = "uploader", slack_team_id = "T01234567", slack_channel_id = "C01234567", enabled = false }
    ai_health = {
      enabled              = true
      allowed_model_ids    = ["amazon.nova-lite-v1:0", "jp.amazon.nova-2-lite-v1:0"]
      model_id             = "amazon.nova-lite-v1:0"
      existing_budget_name = "existing"
      input_bound          = { model_id = "amazon.nova-lite-v1:0", prompt_version = "advice-v1", overhead_tokens = 88 }
      price = {
        model_id   = "amazon.nova-lite-v1:0", version = "fixture", valid_from = "2026-12-01T00:00:00"
        input_rate = 0.072, output_rate = 0.288
      }
    }
  }
  assert {
    condition = (
      alltrue([for schedule in output.batch_schedules : !schedule.enabled]) &&
      length(data.aws_ecr_image.scheduled_batch) == 0 && length(aws_budgets_budget.bedrock) == 0 &&
      one(aws_cloudwatch_metric_alarm.bedrock_cost[0].alarm_actions) == aws_sns_topic.nutrition[0].arn &&
      !strcontains(aws_ecs_task_definition.nutrition[0].container_definitions, "SPRING_APPLICATION_JSON") &&
      !strcontains(aws_ecs_task_definition.nutrition_export[0].container_definitions, "SPRING_APPLICATION_JSON") &&
      length(aws_iam_role_policy.bedrock) == 2 && alltrue([for policy in aws_iam_role_policy.bedrock :
        jsondecode(policy.policy).Statement == [
          { Effect = "Allow", Action = "bedrock:InvokeModel", Resource = ["arn:aws:bedrock:ap-northeast-1:123456789012:project/default"] },
          { Effect = "Allow", Action = "bedrock:InvokeModel", Resource = ["arn:aws:bedrock:ap-northeast-1::foundation-model/amazon.nova-lite-v1:0"] }
        ]
      ])
    )
    error_message = "手動だけでも東京の選択モデルを利用でき、既存予算と重複しないことを確認してください。"
  }
}

run "stop_analysis_retain_budget" {
  command = apply
  variables {
    ai_health = { budget_emails = ["operations@example.test"] }
  }
  assert {
    condition = (
      alltrue([for schedule in output.batch_schedules : !schedule.enabled]) &&
      length(aws_iam_role_policy.bedrock) == 0 && length(local.ai_health_environment) == 0 &&
      length(aws_cloudwatch_metric_alarm.bedrock) == 0 && length(aws_cloudwatch_metric_alarm.bedrock_cost) == 0 &&
      length(aws_budgets_budget.bedrock) == 1
    )
    error_message = "実通信の停止時も設定済みの月次予算通知だけは維持してください。"
  }
}

run "reject_disabled_analysis_schedule" {
  command = plan
  variables {
    batch_alarm_topic_arn = "arn:aws:sns:ap-northeast-1:123456789012:operations"
    batch_schedules       = { ai_health_weekly = { enabled = true } }
  }
  expect_failures = [var.batch_schedules]
}

run "reject_global_profile" {
  command = plan
  variables {
    ai_health = { enabled = true, stub = true, model_id = "global.amazon.nova-2-lite-v1:0", allowed_model_ids = ["global.amazon.nova-2-lite-v1:0"] }
  }
  expect_failures = [var.ai_health]
}

run "reject_unverified_live_configuration" {
  command = plan
  variables {
    batch_alarm_topic_arn = "arn:aws:sns:ap-northeast-1:123456789012:operations"
    ai_health             = { enabled = true, existing_budget_name = "existing" }
  }
  expect_failures = [var.ai_health]
}

run "reject_duplicate_budget" {
  command = plan
  variables {
    ai_health = { existing_budget_name = "existing", budget_emails = ["operations@example.test"] }
  }
  expect_failures = [var.ai_health]
}

run "reject_unmonitored_live_usage" {
  command = plan
  variables {
    batch_alarm_topic_arn = "arn:aws:sns:ap-northeast-1:123456789012:operations"
    ai_health = {
      enabled     = true
      input_bound = { model_id = "jp.amazon.nova-2-lite-v1:0", prompt_version = "advice-v1", overhead_tokens = 77 }
      price = {
        model_id   = "jp.amazon.nova-2-lite-v1:0", version = "fixture", valid_from = "2026-12-01T00:00:00"
        input_rate = 0.396, output_rate = 3.311
      }
    }
  }
  expect_failures = [var.ai_health]
}

run "reject_other_price_model" {
  command = plan
  variables {
    batch_alarm_topic_arn = "arn:aws:sns:ap-northeast-1:123456789012:operations"
    ai_health = {
      enabled              = true
      existing_budget_name = "existing"
      input_bound          = { model_id = "jp.amazon.nova-2-lite-v1:0", prompt_version = "advice-v1", overhead_tokens = 77 }
      price = {
        model_id   = "amazon.nova-lite-v1:0", version = "fixture", valid_from = "2026-12-01T00:00:00"
        input_rate = 0.072, output_rate = 0.288
      }
    }
  }
  expect_failures = [var.ai_health]
}

run "reject_invalid_analysis_limits" {
  command = plan
  variables {
    ai_health = { max_attempts = 4, call_timeout_ms = 10, batch_limit = 101, monthly_budget_usd = 0 }
  }
  expect_failures = [var.ai_health]
}
