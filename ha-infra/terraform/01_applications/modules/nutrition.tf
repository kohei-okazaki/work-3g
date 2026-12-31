# 取込は分析基盤を作らない日にも実行する。3.12 の承認名を追加する際はここも更新する。
locals {
  nutrition_count = var.nutrition_import == null ? 0 : 1
  nutrition_name  = "${local.resource_prefix}-nutrition"
  nutrition_file  = "20260327-mxt_kagsei-mext-000029402_02.xlsx"
  nutrition_input = "foods/import/????????/${local.nutrition_file}"
  nutrition_output = [
    for name in ["food_category.csv.gz", "food.csv.gz", "nutrient.csv.gz", "food_nutrition.csv.gz"] :
    "analysis/????????/${name}"
  ]
  nutrition_container        = "NutritionImportContainer"
  nutrition_export_container = "NutritionExportContainer"
  nutrition_region_account   = "${data.aws_region.current.region}:${data.aws_caller_identity.current.account_id}"
  nutrition_partition        = "arn:${data.aws_partition.current.partition}"
}

resource "aws_cloudwatch_log_group" "nutrition" {
  count             = local.nutrition_count
  name              = "/ecs/${local.nutrition_name}"
  kms_key_id        = aws_kms_key.nutrition_operations[0].arn
  retention_in_days = 30
}

resource "aws_iam_role" "nutrition_execution" {
  count              = local.nutrition_count
  name               = "${local.nutrition_name}-exec"
  assume_role_policy = data.aws_iam_policy_document.ecs_tasks_assume_role.json
}

resource "aws_iam_role_policy" "nutrition_execution" {
  count  = local.nutrition_count
  name   = "${local.nutrition_name}-exec-ssm"
  role   = aws_iam_role.nutrition_execution[0].id
  policy = data.aws_iam_policy_document.ecs_execution_ssm.json
}

resource "aws_iam_role" "nutrition_task" {
  count              = local.nutrition_count
  name               = "${local.nutrition_name}-task"
  assume_role_policy = data.aws_iam_policy_document.ecs_tasks_assume_role.json
}

resource "aws_ecs_task_definition" "nutrition" {
  count                    = local.nutrition_count
  family                   = local.nutrition_name
  requires_compatibilities = ["FARGATE"]
  network_mode             = "awsvpc"
  cpu                      = "512"
  memory                   = "2048"
  execution_role_arn       = aws_iam_role.nutrition_execution[0].arn
  task_role_arn            = aws_iam_role.nutrition_task[0].arn

  lifecycle {
    create_before_destroy = true
  }

  container_definitions = jsonencode([local.nutrition_definition.import])

  depends_on = [
    aws_iam_role_policy.ecs_task_execution_policy,
    aws_iam_role_policy.nutrition_execution,
    aws_iam_role_policy.nutrition_task,
  ]
}

# 取込は原本の読取のみ。日次分析と食品の個別再送は出力側の定義を使用する。
locals {
  nutrition_containers = {
    import = local.nutrition_container
    export = local.nutrition_export_container
  }
  nutrition_definition = var.nutrition_import == null ? {} : {
    for step, container in local.nutrition_containers : step => {
      name      = container
      image     = local.batch_image_uri
      essential = true
      environment = concat(local.batch_base_environment, [
        { name = "AWS_S3_BACKET", value = aws_s3_bucket.app_data.id },
      ])
      secrets = [{
        name      = "SPRING_DATASOURCE_PASSWORD"
        valueFrom = local.db_app_password_parameter_arn
      }]
      logConfiguration = {
        logDriver = "awslogs"
        options = {
          awslogs-group         = aws_cloudwatch_log_group.nutrition[0].name
          awslogs-region        = data.aws_region.current.region
          awslogs-stream-prefix = step
        }
      }
    }
  }
}

resource "aws_iam_role" "nutrition_export" {
  count              = local.nutrition_count
  name               = "${local.nutrition_name}-export"
  assume_role_policy = data.aws_iam_policy_document.ecs_tasks_assume_role.json
}

resource "aws_iam_role_policy_attachment" "nutrition_export" {
  count      = local.nutrition_count
  role       = aws_iam_role.nutrition_export[0].name
  policy_arn = aws_iam_policy.nutrition_export[0].arn
}

resource "aws_ecs_task_definition" "nutrition_export" {
  count                    = local.nutrition_count
  family                   = "${local.nutrition_name}-export"
  requires_compatibilities = ["FARGATE"]
  network_mode             = "awsvpc"
  cpu                      = "512"
  memory                   = "2048"
  execution_role_arn       = aws_iam_role.nutrition_execution[0].arn
  task_role_arn            = aws_iam_role.nutrition_export[0].arn
  container_definitions    = jsonencode([local.nutrition_definition.export])

  lifecycle {
    create_before_destroy = true
  }

  depends_on = [
    aws_iam_role_policy.ecs_task_execution_policy,
    aws_iam_role_policy.nutrition_execution,
    aws_iam_role_policy_attachment.nutrition_export,
    aws_iam_role_policy.daily_analysis,
  ]
}

# 通常の管理 API と日次 Batch の広い S3 許可から食品領域を除く。
resource "aws_iam_role_policy" "protect_nutrition" {
  for_each = var.nutrition_import == null ? {} : {
    root  = aws_iam_role.root_api_task_role.id
    batch = aws_iam_role.batch_task_role.id
  }
  name = "${local.nutrition_name}-exclude"
  role = each.value
  policy = jsonencode({
    Version = "2012-10-17"
    Statement = [{
      Effect = "Deny"
      Action = ["s3:GetObject*", "s3:PutObject*", "s3:DeleteObject*"]
      # 移行前のディレクトリも通常タスクからは引き続き保護する。
      Resource = concat([
        "${aws_s3_bucket.app_data.arn}/foods/*",
        "${aws_s3_bucket.app_data.arn}/analysis/????????/foods/*",
      ], local.nutrition_objects.output)
    }]
  })
}

# Bucket Key 無効の共用 KMS 鍵。各権限を同じ S3 オブジェクトの暗号化コンテキストに限定する。
locals {
  nutrition_objects = {
    input  = "${aws_s3_bucket.app_data.arn}/${local.nutrition_input}"
    output = [for key in local.nutrition_output : "${aws_s3_bucket.app_data.arn}/${key}"]
    daily = [
      for file in ["health_info", "user", "api_log", "batch_log"] :
      "${aws_s3_bucket.app_data.arn}/analysis/????????/${file}.csv.gz"
    ]
  }
  nutrition_kms = {
    for name, arn in local.nutrition_objects : name => {
      Effect   = "Allow"
      Resource = aws_kms_key.app_data.arn
      Condition = {
        StringEquals = { "kms:ViaService" = "s3.${data.aws_region.current.region}.amazonaws.com" }
        StringLike   = { "kms:EncryptionContext:aws:s3:arn" = arn }
      }
    }
  }
}

resource "aws_iam_role_policy" "nutrition_upload" {
  count = try(var.nutrition_import.enabled, false) ? 1 : 0
  name  = "${local.nutrition_name}-upload"
  role  = var.nutrition_import.upload_role_name
  policy = jsonencode({
    Version = "2012-10-17"
    Statement = [
      {
        Effect   = "Allow"
        Action   = "s3:PutObject"
        Resource = local.nutrition_objects.input
        Condition = { StringEquals = {
          "s3:x-amz-server-side-encryption"                = "aws:kms"
          "s3:x-amz-server-side-encryption-aws-kms-key-id" = aws_kms_key.app_data.arn
        } }
      },
      merge(local.nutrition_kms.input, { Action = "kms:GenerateDataKey" }),
    ]
  })

  # 定時起動と通知の準備中にアップロード可能な期間を作らない。
  depends_on = [
    aws_scheduler_schedule.nutrition,
    aws_cloudwatch_metric_alarm.nutrition,
    aws_s3_bucket_server_side_encryption_configuration.app_data,
    aws_s3_bucket_public_access_block.app_data,
    aws_iam_role_policy.protect_nutrition,
  ]
}

resource "aws_iam_role_policy" "nutrition_task" {
  count = local.nutrition_count
  name  = "${local.nutrition_name}-import"
  role  = aws_iam_role.nutrition_task[0].id
  policy = jsonencode({
    Version = "2012-10-17"
    Statement = [
      { Effect = "Allow", Action = "s3:GetObject", Resource = local.nutrition_objects.input },
      merge(local.nutrition_kms.input, { Action = "kms:Decrypt" }),
      {
        Effect    = "Allow"
        Action    = "s3:ListBucket"
        Resource  = aws_s3_bucket.app_data.arn
        Condition = { StringLike = { "s3:prefix" = local.nutrition_input } }
      },
    ]
  })
}

# 既存の日次4ジョブは putFile の所有者用 ACL と Slack 通知を使用する。
resource "aws_iam_role_policy" "daily_analysis" {
  count = local.nutrition_count
  name  = "${local.nutrition_name}-daily"
  role  = aws_iam_role.nutrition_export[0].id
  policy = jsonencode({
    Version = "2012-10-17"
    Statement = [
      {
        Effect    = "Allow"
        Action    = ["s3:PutObject", "s3:PutObjectAcl"]
        Resource  = local.nutrition_objects.daily
        Condition = { StringEquals = { "s3:x-amz-acl" = "bucket-owner-full-control" } }
      },
      merge(local.nutrition_kms.daily, { Action = "kms:GenerateDataKey" }),
      {
        Effect   = "Allow"
        Action   = "ssm:GetParameter"
        Resource = "${trimsuffix(local.app_ssm_parameter_prefix_arn, "*")}slack_token"
      },
    ]
  })
}

# 一覧を食品キーに限定し、4表の上書きは照合済み ETag の場合だけ許す。
resource "aws_iam_policy" "nutrition_export" {
  count = local.nutrition_count
  name  = "${local.nutrition_name}-export"
  policy = jsonencode({
    Version = "2012-10-17"
    Statement = [
      {
        Effect    = "Allow"
        Action    = "s3:ListBucket"
        Resource  = aws_s3_bucket.app_data.arn
        Condition = { StringLike = { "s3:prefix" = local.nutrition_output } }
      },
      { Effect = "Allow", Action = "s3:GetObject", Resource = local.nutrition_objects.output },
      {
        Effect    = "Allow"
        Action    = "s3:PutObject"
        Resource  = local.nutrition_objects.output
        Condition = { StringEquals = { "s3:if-none-match" = "*" } }
      },
      {
        Effect    = "Allow"
        Action    = "s3:PutObject"
        Resource  = local.nutrition_objects.output
        Condition = { Null = { "s3:if-match" = "false" } }
      },
      merge(local.nutrition_kms.output, { Action = ["kms:GenerateDataKey", "kms:Decrypt"] }),
    ]
  })
}
