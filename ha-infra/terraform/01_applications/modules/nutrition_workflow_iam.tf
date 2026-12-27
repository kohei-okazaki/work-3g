resource "aws_iam_role" "nutrition_workflow" {
  count = local.nutrition_count
  name  = "${local.nutrition_name}-workflow"
  assume_role_policy = jsonencode({
    Version = "2012-10-17"
    Statement = [{
      Effect    = "Allow"
      Action    = "sts:AssumeRole"
      Principal = { Service = "states.amazonaws.com" }
      Condition = {
        StringEquals = { "aws:SourceAccount" = data.aws_caller_identity.current.account_id }
        ArnEquals = {
          "aws:SourceArn" = "${local.nutrition_partition}:states:${local.nutrition_region_account}:stateMachine:${local.nutrition_name}"
        }
      }
    }]
  })
}

resource "aws_iam_role_policy" "nutrition_workflow" {
  count = local.nutrition_count
  name  = "${local.nutrition_name}-workflow"
  role  = aws_iam_role.nutrition_workflow[0].id
  policy = jsonencode({
    Version = "2012-10-17"
    Statement = [
      {
        Effect    = "Allow"
        Action    = "ecs:RunTask"
        Resource  = [aws_ecs_task_definition.nutrition[0].arn, aws_ecs_task_definition.nutrition_export[0].arn]
        Condition = { ArnEquals = { "ecs:cluster" = aws_ecs_cluster.main.arn } }
      },
      {
        Effect   = "Allow"
        Action   = ["ecs:DescribeTasks", "ecs:StopTask"]
        Resource = "${local.nutrition_partition}:ecs:${local.nutrition_region_account}:task/${local.cluster_name}/*"
      },
      {
        Effect   = "Allow"
        Action   = ["events:PutTargets", "events:PutRule", "events:DescribeRule"]
        Resource = "${local.nutrition_partition}:events:${local.nutrition_region_account}:rule/StepFunctionsGetEventsForECSTaskRule"
      },
      {
        Effect    = "Allow"
        Action    = "iam:PassRole"
        Resource  = [aws_iam_role.nutrition_execution[0].arn, aws_iam_role.nutrition_task[0].arn, aws_iam_role.nutrition_export[0].arn]
        Condition = { StringEquals = { "iam:PassedToService" = "ecs-tasks.amazonaws.com" } }
      },
      { Effect = "Allow", Action = "s3:GetObject", Resource = local.nutrition_objects.results },
      merge(local.nutrition_kms.results, { Action = "kms:Decrypt" }),
      { Effect = "Allow", Action = "sns:Publish", Resource = aws_sns_topic.nutrition[0].arn },
      {
        Effect   = "Allow"
        Action   = ["kms:GenerateDataKey*", "kms:Decrypt"]
        Resource = aws_kms_key.nutrition_operations[0].arn
        Condition = { StringEquals = {
          "kms:ViaService" = "sns.${data.aws_region.current.region}.amazonaws.com"
        } }
      },
      {
        # Step Functions のログ配信 API はリソース ARN を指定できない。
        Effect = "Allow"
        Action = [
          "logs:CreateLogDelivery", "logs:GetLogDelivery", "logs:UpdateLogDelivery",
          "logs:DeleteLogDelivery", "logs:ListLogDeliveries", "logs:PutResourcePolicy",
          "logs:DescribeResourcePolicies", "logs:DescribeLogGroups",
        ]
        Resource = "*"
      }
    ]
  })
}
