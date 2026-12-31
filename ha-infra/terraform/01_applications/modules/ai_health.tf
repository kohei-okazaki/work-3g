# アプリの BedrockProperties が扱う国内経路のみ。許可リストに複数あっても選択中の1経路に絞る。
locals {
  bedrock_models = {
    "jp.amazon.nova-2-lite-v1:0" = {
      foundation = "amazon.nova-2-lite-v1:0"
      regions    = ["ap-northeast-1", "ap-northeast-3"]
      profile    = true
      max_output = 64000
    }
    "amazon.nova-lite-v1:0" = {
      foundation = "amazon.nova-lite-v1:0"
      regions    = ["ap-northeast-1"]
      profile    = false
      max_output = 10000
    }
  }
  bedrock_live    = var.ai_health.enabled && !var.ai_health.stub
  bedrock_model   = try(local.bedrock_models[var.ai_health.model_id], null)
  bedrock_source  = "arn:${data.aws_partition.current.partition}:bedrock:${data.aws_region.current.region}:${data.aws_caller_identity.current.account_id}"
  bedrock_profile = "${local.bedrock_source}:inference-profile/${var.ai_health.model_id}"
  bedrock_foundations = [for region in try(local.bedrock_model.regions, []) :
    "arn:${data.aws_partition.current.partition}:bedrock:${region}::foundation-model/${local.bedrock_model.foundation}"
  ]

  # Converse は projectIdentifier を省略するため送信元の既定プロジェクトを使用する。
  bedrock_policy = jsonencode({
    Version = "2012-10-17"
    Statement = [
      {
        Effect   = "Allow"
        Action   = "bedrock:InvokeModel"
        Resource = concat(["${local.bedrock_source}:project/default"], try(local.bedrock_model.profile, false) ? [local.bedrock_profile] : [])
      },
      merge({
        Effect   = "Allow"
        Action   = "bedrock:InvokeModel"
        Resource = local.bedrock_foundations
        }, try(local.bedrock_model.profile, false) ? {
        Condition = { ArnEquals = { "bedrock:InferenceProfileArn" = local.bedrock_profile } }
      } : {})
    ]
  })

  # Spring Boot の階層設定と単価リストを2つの入口で共有。認証情報、通知先は含めない。
  ai_health_price = var.ai_health.price == null ? [] : [merge({
    "model-id"           = var.ai_health.price.model_id
    region               = data.aws_region.current.region
    currency             = "USD"
    version              = var.ai_health.price.version
    "valid-from"         = var.ai_health.price.valid_from
    "input-rate"         = var.ai_health.price.input_rate
    "output-rate"        = var.ai_health.price.output_rate
    "max-additional-usd" = var.ai_health.price.max_additional_usd
  }, var.ai_health.price.valid_until == null ? {} : { "valid-until" = var.ai_health.price.valid_until })]

  ai_health_environment = !var.ai_health.enabled ? [] : [{
    name = "SPRING_APPLICATION_JSON"
    value = jsonencode({
      aws = {
        region = data.aws_region.current.region
        bedrock = {
          enabled                    = var.ai_health.enabled
          stubflag                   = var.ai_health.stub
          "model-id"                 = var.ai_health.model_id
          connection                 = { timeout = var.ai_health.connect_timeout_ms }
          socket                     = { timeout = var.ai_health.socket_timeout_ms }
          "api-call-attempt-timeout" = var.ai_health.attempt_timeout_ms
          "api-call-timeout"         = var.ai_health.call_timeout_ms
          "max-attempts"             = var.ai_health.max_attempts
          "max-tokens"               = var.ai_health.max_output_tokens
        }
      }
      "ai-health" = {
        usage = {
          "max-input-tokens"   = var.ai_health.max_input_tokens
          "manual-daily-limit" = var.ai_health.manual_daily_limit
          "daily-limit"        = var.ai_health.daily_limit
          "batch-limit"        = var.ai_health.batch_limit
          "monthly-budget-usd" = var.ai_health.monthly_budget_usd
          prices               = local.ai_health_price
        }
        "input-bound" = var.ai_health.input_bound == null ? null : {
          "model-id"        = var.ai_health.input_bound.model_id
          "prompt-version"  = var.ai_health.input_bound.prompt_version
          "overhead-tokens" = var.ai_health.input_bound.overhead_tokens
        }
      }
    })
  }]
}

resource "aws_iam_role_policy" "bedrock" {
  for_each = local.bedrock_live ? {
    dashboard = aws_iam_role.dashboard_task_role.id
    batch     = aws_iam_role.batch_task_role.id
  } : {}
  name   = "${local.resource_prefix}-${each.key}-bedrock"
  role   = each.value
  policy = local.bedrock_policy

  # 手動だけを先に有効にしても、監視と管理対象の予算が整う前に推論権限を付与しない。
  depends_on = [
    aws_cloudwatch_metric_alarm.bedrock,
    aws_cloudwatch_metric_alarm.bedrock_cost,
    aws_budgets_budget.bedrock,
  ]
}
