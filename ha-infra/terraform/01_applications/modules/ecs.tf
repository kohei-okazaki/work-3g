# CD が更新したサービスの実際のリビジョンからタグを引き継ぐ。
# 未配布の新しいリビジョンや他のリポジトリのタグは採用しない。
locals {
  cluster_name = "${local.resource_prefix}-cluster"
  service_containers = {
    ha-dashboard = "DashboardContainer"
    ha-api       = "ApiContainer"
    ha-root-api  = "RootApiContainer"
    ha-track     = "TrackContainer"
  }
  deployed_images = {
    for name, container in local.service_containers :
    name => one([
      for item in jsondecode(data.aws_ecs_task_definition.deployed[name].container_definitions) :
      item.image if item.name == container
    ]) if !var.bootstrap_ecs_services
  }
}

data "aws_ecs_service" "deployed" {
  for_each = var.bootstrap_ecs_services ? {} : local.service_containers

  cluster_arn  = "arn:${data.aws_partition.current.partition}:ecs:${data.aws_region.current.region}:${data.aws_caller_identity.current.account_id}:cluster/${local.cluster_name}"
  service_name = "${local.resource_prefix}-${each.key}-service"
}

data "aws_ecs_task_definition" "deployed" {
  for_each = data.aws_ecs_service.deployed

  task_definition = each.value.task_definition
}

resource "aws_ecs_cluster" "main" {
  name = local.cluster_name

  setting {
    name  = "containerInsights"
    value = "disabled"
  }
}

resource "aws_ecs_task_definition" "dashboard" {
  lifecycle {
    create_before_destroy = true

    precondition {
      condition     = try(startswith(local.dashboard_image_uri, "${aws_ecr_repository.dashboard.repository_url}:"), false)
      error_message = "配布中の ha-dashboard のコンテナ名または ECR リポジトリが一致しません。"
    }
  }

  track_latest             = true
  family                   = "${local.resource_prefix}-ha-dashboard"
  requires_compatibilities = ["FARGATE"]
  network_mode             = "awsvpc"
  cpu                      = "256"
  memory                   = "512"
  execution_role_arn       = aws_iam_role.dashboard_task_execution_role.arn
  task_role_arn            = aws_iam_role.dashboard_task_role.arn

  runtime_platform {
    operating_system_family = "LINUX"
    cpu_architecture        = "X86_64"
  }

  container_definitions = jsonencode([
    {
      name      = "DashboardContainer"
      image     = local.dashboard_image_uri
      essential = true

      portMappings = [
        {
          containerPort = local.dashboard_container_port
          protocol      = "tcp"
        }
      ]

      environment = local.dashboard_environment

      secrets = [
        {
          name      = "SPRING_DATASOURCE_PASSWORD"
          valueFrom = local.db_app_password_parameter_arn
        }
      ]

      logConfiguration = {
        logDriver = "awslogs"
        options = {
          awslogs-group         = aws_cloudwatch_log_group.dashboard.name
          awslogs-region        = data.aws_region.current.region
          awslogs-stream-prefix = "ha-dashboard"
        }
      }
    }
  ])

  depends_on = [
    aws_iam_role_policy.ecs_task_execution_policy["dashboard"],
    aws_iam_role_policy.dashboard_execution_ssm_policy,
    aws_iam_role_policy.dashboard_task_app_policy,
    aws_iam_role_policy.bedrock,
  ]
}

resource "aws_ecs_service" "dashboard" {
  name                               = "${local.resource_prefix}-ha-dashboard-service"
  cluster                            = aws_ecs_cluster.main.id
  task_definition                    = aws_ecs_task_definition.dashboard.arn
  desired_count                      = var.dashboard_desired_count
  launch_type                        = "FARGATE"
  deployment_minimum_healthy_percent = 0
  deployment_maximum_percent         = 100
  health_check_grace_period_seconds  = contains(keys(local.alb_services), "dashboard") ? local.alb_targets.dashboard.grace_seconds : 0

  dynamic "load_balancer" {
    for_each = lookup(aws_lb_target_group.public, "dashboard", null)[*]
    content {
      target_group_arn = load_balancer.value.arn
      container_name   = local.service_containers["ha-dashboard"]
      container_port   = local.dashboard_container_port
    }
  }

  # ECS 登録前に転送ルールと SG を用意し、解除時は逆順にする。
  depends_on = [aws_lb_listener_rule.https, aws_security_group_rule.from_public_alb]

  network_configuration {
    subnets = aws_subnet.public[*].id
    security_groups = [
      aws_security_group.dashboard_ingress.id,
      aws_security_group.shared_db_client.id,
      aws_security_group.internal_app_client.id,
    ]
    assign_public_ip = true
  }
}

resource "aws_ecs_task_definition" "api" {
  lifecycle {
    create_before_destroy = true

    precondition {
      condition     = try(startswith(local.api_image_uri, "${aws_ecr_repository.api.repository_url}:"), false)
      error_message = "配布中の ha-api のコンテナ名または ECR リポジトリが一致しません。"
    }
  }

  track_latest             = true
  family                   = "${local.resource_prefix}-ha-api"
  requires_compatibilities = ["FARGATE"]
  network_mode             = "awsvpc"
  cpu                      = "256"
  memory                   = "512"
  execution_role_arn       = aws_iam_role.api_task_execution_role.arn
  task_role_arn            = aws_iam_role.api_task_role.arn

  runtime_platform {
    operating_system_family = "LINUX"
    cpu_architecture        = "X86_64"
  }

  container_definitions = jsonencode([
    {
      name      = "ApiContainer"
      image     = local.api_image_uri
      essential = true

      portMappings = [
        {
          containerPort = local.api_container_port
          protocol      = "tcp"
        },
        {
          containerPort = local.api_alb_port
          protocol      = "tcp"
        }
      ]

      environment = local.api_environment

      secrets = [
        {
          name      = "SPRING_DATASOURCE_PASSWORD"
          valueFrom = local.db_app_password_parameter_arn
        }
      ]

      logConfiguration = {
        logDriver = "awslogs"
        options = {
          awslogs-group         = aws_cloudwatch_log_group.api.name
          awslogs-region        = data.aws_region.current.region
          awslogs-stream-prefix = "ha-api"
        }
      }
    }
  ])

  depends_on = [
    aws_iam_role_policy.ecs_task_execution_policy["api"],
    aws_iam_role_policy.api_execution_ssm_policy,
    aws_iam_role_policy.api_task_app_policy,
  ]
}

resource "aws_ecs_service" "api" {
  name                               = "${local.resource_prefix}-ha-api-service"
  cluster                            = aws_ecs_cluster.main.id
  task_definition                    = aws_ecs_task_definition.api.arn
  desired_count                      = var.api_desired_count
  launch_type                        = "FARGATE"
  deployment_minimum_healthy_percent = 0
  deployment_maximum_percent         = 100
  health_check_grace_period_seconds  = contains(keys(local.alb_services), "api") ? local.alb_targets.api.grace_seconds : 0

  dynamic "load_balancer" {
    for_each = lookup(aws_lb_target_group.public, "api", null)[*]
    content {
      target_group_arn = load_balancer.value.arn
      container_name   = local.service_containers["ha-api"]
      container_port   = local.api_alb_port
    }
  }

  # ECS 登録前に転送ルールと SG を用意し、解除時は逆順にする。
  depends_on = [aws_lb_listener_rule.https, aws_security_group_rule.from_public_alb]

  network_configuration {
    subnets = aws_subnet.public[*].id
    security_groups = [
      aws_security_group.api_task.id,
      aws_security_group.shared_db_client.id,
      aws_security_group.internal_app_client.id,
    ]
    assign_public_ip = true
  }

  service_registries {
    registry_arn = aws_service_discovery_service.api.arn
  }
}

resource "aws_ecs_task_definition" "track" {
  lifecycle {
    create_before_destroy = true

    precondition {
      condition     = try(startswith(local.track_image_uri, "${aws_ecr_repository.track.repository_url}:"), false)
      error_message = "配布中の ha-track のコンテナ名または ECR リポジトリが一致しません。"
    }
  }

  track_latest             = true
  family                   = "${local.resource_prefix}-ha-track"
  requires_compatibilities = ["FARGATE"]
  network_mode             = "awsvpc"
  cpu                      = "256"
  memory                   = "512"
  execution_role_arn       = aws_iam_role.track_task_execution_role.arn
  task_role_arn            = aws_iam_role.track_task_role.arn

  runtime_platform {
    operating_system_family = "LINUX"
    cpu_architecture        = "X86_64"
  }

  container_definitions = jsonencode([
    {
      name      = "TrackContainer"
      image     = local.track_image_uri
      essential = true

      command = [
        "gunicorn",
        "--bind", "0.0.0.0:${local.track_container_port}",
        "--access-logfile", "-",
        "--access-logformat", "%(m)s %(s)s %(L)s",
        "--error-logfile", "-",
        "ha_track.wsgi:application",
      ]

      portMappings = [
        {
          containerPort = local.track_container_port
          protocol      = "tcp"
        }
      ]

      environment = local.track_environment

      secrets = [
        {
          name      = "DJANGO_SECRET_KEY"
          valueFrom = local.track_django_secret_key_parameter_arn
        },
        {
          name      = "TRACK_SIGNING_KEY"
          valueFrom = local.track_signing_key_parameter_arn
        }
      ]

      logConfiguration = {
        logDriver = "awslogs"
        options = {
          awslogs-group         = aws_cloudwatch_log_group.track.name
          awslogs-region        = data.aws_region.current.region
          awslogs-stream-prefix = "ha-track"
        }
      }
    }
  ])

  depends_on = [
    aws_iam_role_policy.ecs_task_execution_policy["track"],
    aws_iam_role_policy.track_execution_ssm_policy,
    aws_iam_role_policy.track_task_dynamodb_policy,
  ]
}

resource "aws_ecs_service" "track" {
  name                               = "${local.resource_prefix}-ha-track-service"
  cluster                            = aws_ecs_cluster.main.id
  task_definition                    = aws_ecs_task_definition.track.arn
  desired_count                      = var.track_desired_count
  launch_type                        = "FARGATE"
  deployment_minimum_healthy_percent = 0
  deployment_maximum_percent         = 100

  network_configuration {
    subnets = aws_subnet.public[*].id
    security_groups = [
      aws_security_group.track_task.id,
    ]
    assign_public_ip = true
  }

  service_registries {
    registry_arn = aws_service_discovery_service.track.arn
  }
}

resource "aws_ecs_task_definition" "root_api" {
  lifecycle {
    create_before_destroy = true

    precondition {
      condition     = try(startswith(local.root_api_image_uri, "${aws_ecr_repository.root_api.repository_url}:"), false)
      error_message = "配布中の ha-root-api のコンテナ名または ECR リポジトリが一致しません。"
    }
  }

  track_latest             = true
  family                   = "${local.resource_prefix}-ha-root-api"
  requires_compatibilities = ["FARGATE"]
  network_mode             = "awsvpc"
  cpu                      = "256"
  memory                   = "512"
  execution_role_arn       = aws_iam_role.root_api_task_execution_role.arn
  task_role_arn            = aws_iam_role.root_api_task_role.arn

  runtime_platform {
    operating_system_family = "LINUX"
    cpu_architecture        = "X86_64"
  }

  container_definitions = jsonencode([
    {
      name      = "RootApiContainer"
      image     = local.root_api_image_uri
      essential = true

      portMappings = [
        {
          containerPort = local.root_api_container_port
          protocol      = "tcp"
        },
        {
          containerPort = local.root_api_alb_port
          protocol      = "tcp"
        }
      ]

      environment = local.root_api_environment

      secrets = [
        {
          name      = "SPRING_DATASOURCE_PASSWORD"
          valueFrom = local.db_app_password_parameter_arn
        }
      ]

      logConfiguration = {
        logDriver = "awslogs"
        options = {
          awslogs-group         = aws_cloudwatch_log_group.root_api.name
          awslogs-region        = data.aws_region.current.region
          awslogs-stream-prefix = "ha-root-api"
        }
      }
    }
  ])

  depends_on = [
    aws_iam_role_policy.ecs_task_execution_policy["root_api"],
    aws_iam_role_policy.root_api_execution_ssm_policy,
    aws_iam_role_policy.root_api_task_app_policy,
    aws_iam_role_policy.root_api_task_aws_access_policy,
  ]
}

resource "aws_ecs_service" "root_api" {
  name                               = "${local.resource_prefix}-ha-root-api-service"
  cluster                            = aws_ecs_cluster.main.id
  task_definition                    = aws_ecs_task_definition.root_api.arn
  desired_count                      = var.root_api_desired_count
  launch_type                        = "FARGATE"
  deployment_minimum_healthy_percent = 0
  deployment_maximum_percent         = 100
  health_check_grace_period_seconds  = contains(keys(local.alb_services), "root_api") ? local.alb_targets.root_api.grace_seconds : 0

  dynamic "load_balancer" {
    for_each = lookup(aws_lb_target_group.public, "root_api", null)[*]
    content {
      target_group_arn = load_balancer.value.arn
      container_name   = local.service_containers["ha-root-api"]
      container_port   = local.root_api_alb_port
    }
  }

  # ECS 登録前に転送ルールと SG を用意し、解除時は逆順にする。
  depends_on = [aws_lb_listener_rule.https, aws_security_group_rule.from_public_alb]

  network_configuration {
    subnets = aws_subnet.public[*].id
    security_groups = [
      aws_security_group.root_api_task.id,
      aws_security_group.shared_db_client.id,
      aws_security_group.internal_app_client.id,
    ]
    assign_public_ip = true
  }

  service_registries {
    registry_arn = aws_service_discovery_service.root_api.arn
  }
}

resource "aws_ecs_task_definition" "batch" {
  family                   = "${local.resource_prefix}-ha-batch"
  requires_compatibilities = ["FARGATE"]
  network_mode             = "awsvpc"
  cpu                      = "256"
  memory                   = "512"
  execution_role_arn       = aws_iam_role.batch_task_execution_role.arn
  task_role_arn            = aws_iam_role.batch_task_role.arn

  lifecycle {
    create_before_destroy = true
  }

  runtime_platform {
    operating_system_family = "LINUX"
    cpu_architecture        = "X86_64"
  }

  container_definitions = jsonencode([
    {
      name      = "BatchContainer"
      image     = local.batch_image_uri
      essential = true

      environment = local.batch_environment

      secrets = [
        {
          name      = "TRACK_SIGNING_KEY"
          valueFrom = local.track_signing_key_parameter_arn
        },
        {
          name      = "SPRING_DATASOURCE_PASSWORD"
          valueFrom = local.db_app_password_parameter_arn
        }
      ]

      logConfiguration = {
        logDriver = "awslogs"
        options = {
          awslogs-group         = aws_cloudwatch_log_group.batch.name
          awslogs-region        = data.aws_region.current.region
          awslogs-stream-prefix = "ha-batch"
        }
      }
    }
  ])

  depends_on = [
    aws_iam_role_policy.ecs_task_execution_policy["batch"],
    aws_iam_role_policy.batch_execution_ssm_policy,
    aws_iam_role_policy.batch_task_app_policy,
    aws_iam_role_policy.bedrock,
    aws_iam_role_policy.batch_task_aws_access_policy,
  ]
}
