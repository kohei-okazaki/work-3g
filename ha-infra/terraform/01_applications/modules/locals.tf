data "aws_availability_zones" "available" {
  state = "available"
}

data "aws_caller_identity" "current" {}

data "aws_partition" "current" {}

data "aws_region" "current" {}

# API ごとに許可した IPv4 アドレス数を数える。より広い CIDR に含まれる範囲は二重に数えない。
locals {
  api_ipv4_ranges = [
    for cidrs in [var.root_api_allowed_cidrs, var.api_allowed_cidrs] : [
      for cidr in cidrs : {
        address = split("/", cidr)[0]
        prefix  = tonumber(split("/", cidr)[1])
      } if can(cidrnetmask(cidr))
    ]
  ]
  api_ipv4_counts = [
    for ranges in local.api_ipv4_ranges : sum(concat([0], [
      for block in ranges : pow(2, 32 - block.prefix) if !anytrue([
        for parent in ranges : parent.prefix < block.prefix &&
        cidrhost("${block.address}/${parent.prefix}", 0) == parent.address
      ])
    ]))
  ]
}

# アプリ基盤用変数
locals {
  resource_prefix    = "${var.project_name}-${var.app_env}"
  resource_dns_label = trim(replace(lower(local.resource_prefix), "/[^a-z0-9-]/", "-"), "-")

  az_names = slice(data.aws_availability_zones.available.names, 0, var.az_count)

  service_discovery_namespace_name = "${local.resource_dns_label}.local"
  api_service_discovery_name       = "ha-api"
  root_api_service_discovery_name  = "ha-root"
  track_service_discovery_name     = "ha-track"

  db_master_password_parameter_name      = "/${local.resource_prefix}/db/master/password"
  db_app_password_parameter_name         = "/${local.resource_prefix}/db/app/password"
  track_django_secret_key_parameter_name = "/${local.resource_prefix}/ha-track/django-secret-key"

  db_master_password_parameter_selector      = var.db_master_password_parameter_version > 0 ? "${local.db_master_password_parameter_name}:${var.db_master_password_parameter_version}" : local.db_master_password_parameter_name
  db_app_password_parameter_resource         = trim(local.db_app_password_parameter_name, "/")
  app_ssm_parameter_prefix_resource          = trim(var.app_ssm_parameter_prefix, "/")
  track_django_secret_key_parameter_resource = trim(local.track_django_secret_key_parameter_name, "/")

  db_app_password_parameter_arn         = "arn:${data.aws_partition.current.partition}:ssm:${data.aws_region.current.region}:${data.aws_caller_identity.current.account_id}:parameter/${local.db_app_password_parameter_resource}"
  app_ssm_parameter_prefix_arn          = "arn:${data.aws_partition.current.partition}:ssm:${data.aws_region.current.region}:${data.aws_caller_identity.current.account_id}:parameter/${local.app_ssm_parameter_prefix_resource}/*"
  track_django_secret_key_parameter_arn = "arn:${data.aws_partition.current.partition}:ssm:${data.aws_region.current.region}:${data.aws_caller_identity.current.account_id}:parameter/${local.track_django_secret_key_parameter_resource}"
  track_signing_key_parameter_arn       = "arn:${data.aws_partition.current.partition}:ssm:${data.aws_region.current.region}:${data.aws_caller_identity.current.account_id}:parameter/${local.resource_prefix}/ha-track/signing-key"

  db_url = "jdbc:mysql://${aws_db_instance.database.address}:${aws_db_instance.database.port}/${var.db_name}?sslMode=REQUIRED&serverTimezone=Asia/Tokyo"

  dashboard_image_uri = var.bootstrap_ecs_services ? "${aws_ecr_repository.dashboard.repository_url}:dev" : local.deployed_images["ha-dashboard"]
  api_image_uri       = var.bootstrap_ecs_services ? "${aws_ecr_repository.api.repository_url}:dev" : local.deployed_images["ha-api"]
  root_api_image_uri  = var.bootstrap_ecs_services ? "${aws_ecr_repository.root_api.repository_url}:dev" : local.deployed_images["ha-root-api"]
  track_image_uri     = var.bootstrap_ecs_services ? "${aws_ecr_repository.track.repository_url}:dev" : local.deployed_images["ha-track"]
  batch_image_uri     = "${aws_ecr_repository.batch.repository_url}:${var.image_tag}"

  dashboard_container_port = 80
  api_container_port       = 80   # Cloud Map
  api_alb_port             = 8081 # ALB の SG からだけ受信
  root_api_container_port  = 80
  root_api_alb_port        = 8082 # Batch の監視ポートとは別に ALB の SG だけを許可
  track_container_port     = 80

  api_internal_base_url      = "http://${local.api_service_discovery_name}.${local.service_discovery_namespace_name}/api/"
  root_api_internal_base_url = "http://${local.root_api_service_discovery_name}.${local.service_discovery_namespace_name}/api/root/"
  track_internal_hostname    = "${local.track_service_discovery_name}.${local.service_discovery_namespace_name}"
  track_internal_base_url    = "http://${local.track_internal_hostname}/api/"
  track_django_allowed_hosts = var.track_django_allowed_hosts != "" ? var.track_django_allowed_hosts : local.track_internal_hostname

  alb_subnets   = join(",", aws_subnet.public[*].cidr_block)
  dashboard_url = var.environment_domain == "" ? var.health_info_dashboard_url : "https://${local.public_fqdns.dashboard}/"

  dashboard_environment = concat([
    { name = "APP_ALB_HOST", value = lookup(local.public_fqdns, "dashboard", "") },
    { name = "APP_ALB_SUBNETS", value = local.alb_subnets },
    { name = "SPRING_PROFILES_ACTIVE", value = var.app_env },
    { name = "SPRING_FLYWAY_ENABLED", value = "true" },
    { name = "SPRING_FLYWAY_LOCATIONS", value = "classpath:/db/migration" },
    { name = "SPRING_DATASOURCE_URL", value = local.db_url },
    { name = "SPRING_DATASOURCE_USERNAME", value = var.db_app_username },
    { name = "SERVER_PORT", value = tostring(local.dashboard_container_port) },
    { name = "API_LOG_QUEUE_NAME", value = aws_sqs_queue.api_log.name },
    { name = "HEALTHINFO_API_URL", value = local.api_internal_base_url },
    { name = "HEALTHINFO_DASHBOARD_URL", value = local.dashboard_url },
  ], local.ai_health_environment)

  api_environment = [
    { name = "APP_ALB_HOST", value = lookup(local.public_fqdns, "api", "") },
    { name = "APP_ALB_SUBNETS", value = local.alb_subnets },
    { name = "APP_ALB_PORT", value = tostring(local.api_alb_port) },
    { name = "SPRING_PROFILES_ACTIVE", value = var.app_env },
    { name = "SPRING_FLYWAY_ENABLED", value = "false" },
    { name = "SPRING_DATASOURCE_URL", value = local.db_url },
    { name = "SPRING_DATASOURCE_USERNAME", value = var.db_app_username },
    { name = "SERVER_PORT", value = tostring(local.api_container_port) },
    { name = "API_LOG_QUEUE_NAME", value = aws_sqs_queue.api_log.name },
  ]

  root_api_environment = [
    { name = "APP_ALB_HOST", value = lookup(local.public_fqdns, "root_api", "") },
    { name = "APP_ALB_SUBNETS", value = local.alb_subnets },
    { name = "APP_ALB_PORT", value = tostring(local.root_api_alb_port) },
    { name = "SPRING_PROFILES_ACTIVE", value = var.app_env },
    { name = "SPRING_FLYWAY_ENABLED", value = "false" },
    { name = "SPRING_DATASOURCE_URL", value = local.db_url },
    { name = "SPRING_DATASOURCE_USERNAME", value = var.db_app_username },
    { name = "SERVER_PORT", value = tostring(local.root_api_container_port) },
    { name = "API_LOG_QUEUE_NAME", value = aws_sqs_queue.api_log.name },
    { name = "FRONT_URL", value = local.root_front_origin },
    { name = "AWS_S3_BACKET", value = aws_s3_bucket.app_data.id },
  ]

  track_environment = [
    { name = "APP_ENV", value = var.app_env },
    { name = "HEALTH_INFO_DYNAMODB_TABLE_NAME", value = aws_dynamodb_table.health_info.name },
    { name = "DJANGO_ALLOWED_HOSTS", value = local.track_django_allowed_hosts },
    { name = "DJANGO_DEBUG", value = "false" },
  ]

  batch_base_environment = [
    { name = "TZ", value = "Asia/Tokyo" },
    { name = "SPRING_PROFILES_ACTIVE", value = var.app_env },
    { name = "SPRING_FLYWAY_ENABLED", value = "false" },
    { name = "SPRING_DATASOURCE_URL", value = local.db_url },
    { name = "SPRING_DATASOURCE_USERNAME", value = var.db_app_username },
    { name = "API_LOG_QUEUE_NAME", value = aws_sqs_queue.api_log.name },
    { name = "HEALTHINFO_API_URL", value = local.api_internal_base_url },
    { name = "ROOT_API_URL", value = local.root_api_internal_base_url },
    { name = "HEALTHINFO_TRACK_API_URL", value = local.track_internal_base_url },
  ]
  batch_environment = concat(local.batch_base_environment, local.ai_health_environment)
}

# Shared data paths published to the analytics platform.
locals {
  input_prefix         = "monthly/healthinfo/"
  athena_result_prefix = "monthly/athena-results/"
}
