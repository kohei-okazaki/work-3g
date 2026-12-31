output "public_fqdns" {
  value      = local.public_fqdns
  depends_on = [data.aws_route53_zone.public]
}

output "alb_certificate_arn" {
  value      = local.alb_certificate_arn
  depends_on = [data.aws_route53_zone.public]
}

output "cloudfront_certificate_arn" {
  value      = local.cloudfront_certificate_arn
  depends_on = [data.aws_route53_zone.public]
}

output "public_alb_enabled" {
  value = var.enable_public_alb
}

output "alb_dns_name" {
  value = one(aws_lb.public[*].dns_name)
}

output "target_group_arns" {
  value = { for name, group in aws_lb_target_group.public : name => group.arn }
}

output "public_endpoints" {
  value = merge(
    { for name, record in aws_route53_record.alb : name => "https://${local.public_fqdns[name]}${local.alb_services[name].base_path}" },
    length(aws_route53_record.root_front) > 0 ? { root_front = local.root_front_origin } : {}
  )
}

output "vpc_id" {
  value = aws_vpc.main.id
}

output "cluster_name" {
  value = aws_ecs_cluster.main.name
}

output "resource_prefix" {
  value = local.resource_prefix
}

output "service_discovery_namespace_name" {
  value = local.service_discovery_namespace_name
}

output "shared_db_client_security_group_id" {
  value = aws_security_group.shared_db_client.id
}

output "internal_app_client_security_group_id" {
  value = aws_security_group.internal_app_client.id
}

output "bastion_instance_id" {
  value = one(aws_instance.bastion[*].id)
}

output "bastion_public_ip" {
  value = one(aws_instance.bastion[*].public_ip)
}

output "bastion_security_group_id" {
  value = one(aws_security_group.bastion[*].id)
}

output "bastion_ssm_command" {
  value = var.enable_bastion ? "aws ssm start-session --target ${aws_instance.bastion[0].id}" : null
}

output "bastion_ssh_command" {
  value = var.enable_bastion && var.bastion_key_name != "" ? "ssh ec2-user@${aws_instance.bastion[0].public_ip}" : null
}

output "db_endpoint_address" {
  value = aws_db_instance.database.address
}

output "db_port" {
  value = aws_db_instance.database.port
}

output "db_name" {
  value = var.db_name
}

output "db_engine_version" {
  value = var.db_engine_version
}

output "db_master_username" {
  value = var.db_master_username
}

output "db_master_password_parameter_name" {
  value = local.db_master_password_parameter_name
}

output "db_app_username" {
  value = var.db_app_username
}

output "db_app_password_parameter_name" {
  value = local.db_app_password_parameter_name
}

output "app_ssm_parameter_prefix" {
  value = var.app_ssm_parameter_prefix
}

output "api_log_queue_name" {
  value = aws_sqs_queue.api_log.name
}

output "api_log_queue_url" {
  value = aws_sqs_queue.api_log.url
}

output "app_env" {
  value = var.app_env
}

output "app_data_bucket_name" {
  value = aws_s3_bucket.app_data.id
}

output "app_data_bucket_arn" {
  value = aws_s3_bucket.app_data.arn
}

output "health_info_dynamodb_table_name" {
  value = aws_dynamodb_table.health_info.name
}

output "health_info_dynamodb_table_arn" {
  value = aws_dynamodb_table.health_info.arn
}

output "track_django_secret_key_parameter_name" {
  value = local.track_django_secret_key_parameter_name
}

output "secret_storage_policy" {
  value = "Use existing SSM Parameter Store Standard SecureString parameters; no Secrets Manager secret is created. Terraform state still contains the RDS master password value read from SSM."
}

output "dashboard_ecr_repository_url" {
  value = aws_ecr_repository.dashboard.repository_url
}

output "api_ecr_repository_url" {
  value = aws_ecr_repository.api.repository_url
}

output "root_api_ecr_repository_url" {
  value = aws_ecr_repository.root_api.repository_url
}

output "track_ecr_repository_url" {
  value = aws_ecr_repository.track.repository_url
}

output "batch_ecr_repository_url" {
  value = aws_ecr_repository.batch.repository_url
}

output "dashboard_service_name" {
  value = aws_ecs_service.dashboard.name
}

output "dashboard_health_info_api_url" {
  value = local.api_internal_base_url
}

output "dashboard_container_port" {
  value = local.dashboard_container_port
}

output "dashboard_desired_count" {
  value = var.dashboard_desired_count
}

output "dashboard_start_command" {
  value = "aws ecs update-service --cluster ${aws_ecs_cluster.main.name} --service ${aws_ecs_service.dashboard.name} --desired-count 1"
}

output "api_service_name" {
  value = aws_ecs_service.api.name
}

output "api_internal_base_url" {
  value = local.api_internal_base_url
}

output "api_container_port" {
  value = local.api_container_port
}

output "api_desired_count" {
  value = var.api_desired_count
}

output "api_start_command" {
  value = "aws ecs update-service --cluster ${aws_ecs_cluster.main.name} --service ${aws_ecs_service.api.name} --desired-count 1"
}

output "track_service_name" {
  value = aws_ecs_service.track.name
}

output "track_internal_base_url" {
  value = local.track_internal_base_url
}

output "track_container_port" {
  value = local.track_container_port
}

output "track_desired_count" {
  value = var.track_desired_count
}

output "track_start_command" {
  value = "aws ecs update-service --cluster ${aws_ecs_cluster.main.name} --service ${aws_ecs_service.track.name} --desired-count 1"
}

output "root_api_service_name" {
  value = aws_ecs_service.root_api.name
}

output "root_api_internal_base_url" {
  value = local.root_api_internal_base_url
}

output "root_api_container_port" {
  value = local.root_api_container_port
}

output "root_api_desired_count" {
  value = var.root_api_desired_count
}

output "root_api_start_command" {
  value = "aws ecs update-service --cluster ${aws_ecs_cluster.main.name} --service ${aws_ecs_service.root_api.name} --desired-count 1"
}

output "root_front_kms_key_arn" {
  value = one(aws_kms_key.root_front[*].arn)
}

output "root_front_bucket_name" {
  value = one(aws_s3_bucket.root_front[*].bucket)
}

output "root_front_distribution_id" {
  value = one(aws_cloudfront_distribution.root_front[*].id)
}

output "root_front_distribution_domain" {
  value = one(aws_cloudfront_distribution.root_front[*].domain_name)
}

output "root_front_url" {
  value = local.root_front_origin != "" ? local.root_front_origin : null
}

output "nutrition_import" {
  description = "食品成分表の配置と失敗調査に使う識別子"
  value = var.nutrition_import == null ? null : {
    enabled                   = var.nutrition_import.enabled
    bucket                    = aws_s3_bucket.app_data.id
    key_pattern               = local.nutrition_input
    kms_key_arn               = aws_kms_key.app_data.arn
    schedule_arn              = aws_scheduler_schedule.nutrition[0].arn
    schedule_expression       = aws_scheduler_schedule.nutrition[0].schedule_expression
    daily_schedule_arn        = aws_scheduler_schedule.nutrition[1].arn
    daily_schedule_expression = aws_scheduler_schedule.nutrition[1].schedule_expression
    timezone                  = aws_scheduler_schedule.nutrition[0].schedule_expression_timezone
    cluster_arn               = aws_ecs_cluster.main.arn
    import_task_arn           = aws_ecs_task_definition.nutrition[0].arn
    export_task_arn           = aws_ecs_task_definition.nutrition_export[0].arn
    network_configuration = {
      awsvpcConfiguration = {
        assignPublicIp = "ENABLED"
        subnets        = aws_subnet.public[*].id
        securityGroups = [aws_security_group.shared_db_client.id, aws_security_group.internal_app_client.id]
      }
    }
    dlq_url   = aws_sqs_queue.nutrition_dlq[0].id
    log_group = aws_cloudwatch_log_group.nutrition[0].name
  }
}

output "batch_task_definition_arn" {
  value = aws_ecs_task_definition.batch.arn
}

output "batch_log_group_name" {
  value = aws_cloudwatch_log_group.batch.name
}

output "batch_schedules" {
  description = "起動単位ごとの定期受付と参照中のタスク定義"
  value = {
    for key, schedule in local.all_batch_schedules : key => {
      name                = schedule.name
      arn                 = schedule.arn
      enabled             = schedule.state == "ENABLED"
      schedule_expression = schedule.schedule_expression
      timezone            = schedule.schedule_expression_timezone
      task_definition_arn = schedule.target[0].ecs_parameters[0].task_definition_arn
    }
  }
}

output "batch_monitoring" {
  description = "通常バッチの配送失敗とタスク停止の調査先"
  value = var.app_env != "dev" ? null : {
    dlq_url   = aws_sqs_queue.batch_scheduler_dlq[0].id
    log_group = aws_cloudwatch_log_group.batch.name
    rule      = aws_cloudwatch_event_rule.batch_failure[0].name
    topic_arn = local.batch_alarm_topic
  }
}

output "batch_run_command" {
  value = "JOB_NAME=healthCheckBatchJob; RUN_ID=$(date +%Y%m%d%H%M%S%N); aws ecs run-task --cluster ${aws_ecs_cluster.main.name} --launch-type FARGATE --task-definition ${aws_ecs_task_definition.batch.arn} --network-configuration 'awsvpcConfiguration={subnets=[${join(",", aws_subnet.public[*].id)}],securityGroups=[${join(",", local.batch_security_groups)}],assignPublicIp=ENABLED}' --overrides \"$(printf '{\\\"containerOverrides\\\":[{\\\"name\\\":\\\"BatchContainer\\\",\\\"command\\\":[\\\"--spring.batch.job.name=%s\\\",\\\"run.id=%s\\\"]}]}' \"$JOB_NAME\" \"$RUN_ID\")\""
}

output "db_create_database_command" {
  value = "mysql --ssl-mode=REQUIRED -h ${aws_db_instance.database.address} -P ${aws_db_instance.database.port} -u ${var.db_master_username} -p < CREATE_DATABASE.sql"
}

output "db_connect_command" {
  value = "mysql --ssl-mode=REQUIRED -h ${aws_db_instance.database.address} -P ${aws_db_instance.database.port} -u ${var.db_master_username} -p"
}

output "analytics_inputs" {
  description = "分析基盤のtfvarsへ渡す非機密の接続情報"
  value = {
    project_name         = var.project_name
    aws_region           = data.aws_region.current.region
    app_env              = var.app_env
    source_bucket_name   = aws_s3_bucket.app_data.id
    source_kms_key_arn   = aws_kms_key.app_data.arn
    source_data_prefix   = local.input_prefix
    athena_result_prefix = local.athena_result_prefix
  }
}
