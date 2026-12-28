data "aws_prefix_list" "s3" {
  name = "com.amazonaws.${data.aws_region.current.region}.s3"
}

data "aws_prefix_list" "dynamodb" {
  name = "com.amazonaws.${data.aws_region.current.region}.dynamodb"
}

resource "aws_security_group" "shared_db_client" {
  name        = "${local.resource_prefix}-shared-db-client-sg"
  description = "Attach this SG to app services to reach RDS"
  vpc_id      = aws_vpc.main.id

  egress {
    description     = "MySQL to RDS"
    from_port       = 3306
    to_port         = 3306
    protocol        = "tcp"
    security_groups = [aws_security_group.db.id]
  }

}

resource "aws_security_group" "internal_app_client" {
  name        = "${local.resource_prefix}-internal-app-client-sg"
  description = "Attach this SG to app services that call internal app endpoints"
  vpc_id      = aws_vpc.main.id

  # Dashboard、API、管理API、Batch が使用する。Track は専用の SG を使用する。
  egress {
    description     = "HTTP to api tasks"
    from_port       = local.api_container_port
    to_port         = local.api_container_port
    protocol        = "tcp"
    security_groups = [aws_security_group.api_task.id]
  }

  egress {
    description     = "HTTP to root api tasks"
    from_port       = local.root_api_container_port
    to_port         = local.root_api_container_port
    protocol        = "tcp"
    security_groups = [aws_security_group.root_api_task.id]
  }

  egress {
    description     = "HTTP to track tasks"
    from_port       = local.track_container_port
    to_port         = local.track_container_port
    protocol        = "tcp"
    security_groups = [aws_security_group.track_task.id]
  }

  egress {
    description     = "HTTPS to S3 and approved ECS and Java service destinations"
    from_port       = 443
    to_port         = 443
    protocol        = "tcp"
    prefix_list_ids = [data.aws_prefix_list.s3.id]
    cidr_blocks     = setunion(var.https_egress_cidrs.ecs, var.https_egress_cidrs.java)
  }

}

resource "aws_security_group" "db" {
  name        = "${local.resource_prefix}-db-sg"
  description = "RDS MySQL SG"
  vpc_id      = aws_vpc.main.id

  # Replies to allowed MySQL connections are permitted by stateful tracking.
  egress = []

}

resource "aws_security_group_rule" "db_from_app" {
  type                     = "ingress"
  security_group_id        = aws_security_group.db.id
  source_security_group_id = aws_security_group.shared_db_client.id
  from_port                = 3306
  to_port                  = 3306
  protocol                 = "tcp"
  description              = "Allow MySQL from app DB client SG"
}

resource "aws_security_group" "bastion" {
  count = var.enable_bastion ? 1 : 0

  name        = "${local.resource_prefix}-bastion-sg"
  description = "SSH bastion host SG for manual RDS setup"
  vpc_id      = aws_vpc.main.id

  egress {
    description     = "MySQL to RDS"
    from_port       = 3306
    to_port         = 3306
    protocol        = "tcp"
    security_groups = [aws_security_group.db.id]
  }

  egress {
    description     = "Amazon Linux package repositories on S3"
    from_port       = 80
    to_port         = 80
    protocol        = "tcp"
    prefix_list_ids = [data.aws_prefix_list.s3.id]
  }

  egress {
    description     = "HTTPS to S3 and approved Systems Manager destinations"
    from_port       = 443
    to_port         = 443
    protocol        = "tcp"
    prefix_list_ids = [data.aws_prefix_list.s3.id]
    cidr_blocks     = var.https_egress_cidrs.bastion
  }
}

resource "aws_security_group_rule" "bastion_ssh" {
  count = var.enable_bastion && var.bastion_key_name != "" ? 1 : 0

  type              = "ingress"
  security_group_id = aws_security_group.bastion[0].id
  cidr_blocks       = [var.bastion_ssh_allowed_cidr]
  from_port         = 22
  to_port           = 22
  protocol          = "tcp"
  description       = "Allow SSH to bastion host"
}

resource "aws_security_group_rule" "db_from_bastion" {
  count = var.enable_bastion ? 1 : 0

  type                     = "ingress"
  security_group_id        = aws_security_group.db.id
  source_security_group_id = aws_security_group.bastion[0].id
  from_port                = 3306
  to_port                  = 3306
  protocol                 = "tcp"
  description              = "Allow MySQL from bastion host"
}

# Batch の送信は既存の共有 SG で制限し、呼び出し元の識別には専用 SG を使う。
resource "aws_security_group" "batch_client" {
  name        = "${local.resource_prefix}-batch-client-sg"
  description = "Identify Batch as an internal API client"
  vpc_id      = aws_vpc.main.id
  egress      = []
}

resource "aws_security_group" "dashboard_ingress" {
  name        = "${local.resource_prefix}-dashboard-web-sg"
  description = "Dashboard tasks behind the shared ALB"
  vpc_id      = aws_vpc.main.id

  # 既存 SG の説明文だけの変更による置換を避ける。通信制御はルールで管理する。
  lifecycle {
    ignore_changes = [description]
  }

  egress = []
}

resource "aws_security_group" "api_task" {
  name        = "${local.resource_prefix}-api-task-sg"
  description = "API tasks for Dashboard, Batch and the optional shared ALB"
  vpc_id      = aws_vpc.main.id

  # 既存 SG の説明文だけの変更による置換を避ける。通信制御はルールで管理する。
  lifecycle {
    ignore_changes = [description]
  }

  egress = []
}

resource "aws_security_group_rule" "api_from_dashboard" {
  type                     = "ingress"
  security_group_id        = aws_security_group.api_task.id
  source_security_group_id = aws_security_group.dashboard_ingress.id
  from_port                = local.api_container_port
  to_port                  = local.api_container_port
  protocol                 = "tcp"
  description              = "Allow ha-dashboard to call ha-api"
}

resource "aws_security_group_rule" "api_from_batch" {
  type                     = "ingress"
  security_group_id        = aws_security_group.api_task.id
  source_security_group_id = aws_security_group.batch_client.id
  from_port                = local.api_container_port
  to_port                  = local.api_container_port
  protocol                 = "tcp"
  description              = "Allow Batch to call ha-api"
}

resource "aws_security_group" "track_task" {
  name        = "${local.resource_prefix}-track-task-sg"
  description = "Track tasks for Batch"
  vpc_id      = aws_vpc.main.id

  # 既存 SG の説明文だけの変更による置換を避ける。通信制御はルールで管理する。
  lifecycle {
    ignore_changes = [description]
  }

  egress {
    description     = "HTTPS to DynamoDB, S3 and approved ECS destinations"
    from_port       = 443
    to_port         = 443
    protocol        = "tcp"
    prefix_list_ids = [data.aws_prefix_list.dynamodb.id, data.aws_prefix_list.s3.id]
    cidr_blocks     = var.https_egress_cidrs.ecs
  }
}

resource "aws_security_group_rule" "track_from_internal_app" {
  type                     = "ingress"
  security_group_id        = aws_security_group.track_task.id
  source_security_group_id = aws_security_group.batch_client.id
  from_port                = local.track_container_port
  to_port                  = local.track_container_port
  protocol                 = "tcp"
  description              = "Allow internal app services to call ha-track"
}

resource "aws_security_group" "root_api_task" {
  name        = "${local.resource_prefix}-root-api-task-sg"
  description = "Root API tasks for Batch and the optional shared ALB"
  vpc_id      = aws_vpc.main.id

  # 既存 SG の説明文だけの変更による置換を避ける。通信制御はルールで管理する。
  lifecycle {
    ignore_changes = [description]
  }

  egress = []
}

resource "aws_security_group_rule" "root_api_from_internal_app" {
  type                     = "ingress"
  security_group_id        = aws_security_group.root_api_task.id
  source_security_group_id = aws_security_group.batch_client.id
  from_port                = local.root_api_container_port
  to_port                  = local.root_api_container_port
  protocol                 = "tcp"
  description              = "Allow internal app services to call ha-root API"
}

resource "aws_security_group" "public_alb" {
  count = var.enable_public_alb ? 1 : 0

  name        = "${local.resource_prefix}-public-alb-sg"
  description = "Shared public ALB"
  vpc_id      = aws_vpc.main.id

  dynamic "ingress" {
    for_each = [80, 443]
    content {
      description = "Approved IPv4 clients"
      protocol    = "tcp"
      from_port   = ingress.value
      to_port     = ingress.value
      cidr_blocks = var.alb_ingress_cidrs
    }
  }

  dynamic "egress" {
    for_each = local.alb_services
    content {
      description     = "HTTP and health checks to ${egress.key}"
      protocol        = "tcp"
      from_port       = egress.value.port
      to_port         = egress.value.port
      security_groups = [egress.value.security_group_id]
    }
  }
}

resource "aws_security_group_rule" "from_public_alb" {
  for_each = local.alb_services

  type                     = "ingress"
  description              = "HTTP and health checks from the shared ALB"
  security_group_id        = each.value.security_group_id
  source_security_group_id = aws_security_group.public_alb[0].id
  protocol                 = "tcp"
  from_port                = each.value.port
  to_port                  = each.value.port
}
