# 通常バッチの Scheduler から食品取込や食品マスタの出力ロールは使用できない。
resource "aws_iam_role" "batch_scheduler" {
  count = local.batch_scheduler_count
  name  = "${local.batch_scheduler_name}-scheduler"
  assume_role_policy = jsonencode({
    Version = "2012-10-17"
    Statement = [{
      Effect    = "Allow"
      Action    = "sts:AssumeRole"
      Principal = { Service = "scheduler.amazonaws.com" }
      Condition = {
        StringEquals = { "aws:SourceAccount" = data.aws_caller_identity.current.account_id }
        ArnEquals    = { "aws:SourceArn" = aws_scheduler_schedule_group.batch[0].arn }
      }
    }]
  })
}

resource "aws_iam_role_policy" "batch_scheduler" {
  count = local.batch_scheduler_count
  name  = "${local.batch_scheduler_name}-start"
  role  = aws_iam_role.batch_scheduler[0].id
  policy = jsonencode({
    Version = "2012-10-17"
    Statement = [
      {
        Effect    = "Allow"
        Action    = "ecs:RunTask"
        Resource  = aws_ecs_task_definition.batch.arn
        Condition = { ArnEquals = { "ecs:cluster" = aws_ecs_cluster.main.arn } }
      },
      {
        Effect    = "Allow"
        Action    = "iam:PassRole"
        Resource  = [aws_iam_role.batch_task_execution_role.arn, aws_iam_role.batch_task_role.arn]
        Condition = { StringEquals = { "iam:PassedToService" = "ecs-tasks.amazonaws.com" } }
      },
      { Effect = "Allow", Action = "sqs:SendMessage", Resource = aws_sqs_queue.batch_scheduler_dlq[0].arn },
    ]
  })
}
