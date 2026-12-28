resource "aws_vpc" "main" {
  cidr_block           = var.vpc_cidr
  enable_dns_hostnames = true
  enable_dns_support   = true

  # ALB を作らない場合も、旧タスク直接公開設定の移行漏れを検出する。
  lifecycle {
    precondition {
      condition     = var.api_public_allowed_cidr == ""
      error_message = "api_public_allowed_cidr を削除してください。一般 API の公開には enable_public_api と api_allowed_cidrs を使用してください。"
    }
    precondition {
      condition     = var.track_public_allowed_cidr == ""
      error_message = "track_public_allowed_cidr を削除してください。Track は内部通信専用です。"
    }
    precondition {
      condition     = var.root_api_public_allowed_cidr == ""
      error_message = "root_api_public_allowed_cidr を削除してください。管理 API の公開には root_api_allowed_cidrs を使用してください。"
    }
  }
}

resource "aws_internet_gateway" "main" {
  vpc_id = aws_vpc.main.id
}

resource "aws_subnet" "public" {
  count = var.az_count

  vpc_id                  = aws_vpc.main.id
  cidr_block              = var.public_subnet_cidrs[count.index]
  availability_zone       = local.az_names[count.index]
  map_public_ip_on_launch = false

  tags = {
    Name = "${local.resource_prefix}-public-app-${count.index + 1}"
    Type = "public-app"
  }
}

resource "aws_subnet" "private_db" {
  count = var.az_count

  vpc_id                  = aws_vpc.main.id
  cidr_block              = var.private_db_subnet_cidrs[count.index]
  availability_zone       = local.az_names[count.index]
  map_public_ip_on_launch = false

  tags = {
    Name = "${local.resource_prefix}-private-db-${count.index + 1}"
    Type = "private-db"
  }
}

resource "aws_route_table" "public" {
  vpc_id = aws_vpc.main.id

  route {
    cidr_block = "0.0.0.0/0"
    gateway_id = aws_internet_gateway.main.id
  }
}

resource "aws_route_table_association" "public" {
  count = var.az_count

  subnet_id      = aws_subnet.public[count.index].id
  route_table_id = aws_route_table.public.id
}

resource "aws_route_table" "private_db" {
  vpc_id = aws_vpc.main.id
}

resource "aws_route_table_association" "private_db" {
  count = var.az_count

  subnet_id      = aws_subnet.private_db[count.index].id
  route_table_id = aws_route_table.private_db.id
}
