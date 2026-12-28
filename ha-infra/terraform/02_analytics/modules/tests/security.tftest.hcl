mock_provider "aws" {
  override_during = plan
  mock_data "aws_region" {
    defaults = { region = "ap-northeast-1" }
  }
  mock_data "aws_partition" {
    defaults = { partition = "aws" }
  }
  mock_data "aws_caller_identity" {
    defaults = { account_id = "123456789012" }
  }
  mock_resource "aws_athena_workgroup" {
    defaults = { arn = "arn:aws:athena:ap-northeast-1:123456789012:test" }
  }
  mock_resource "aws_glue_catalog_database" {
    defaults = { arn = "arn:aws:glue:ap-northeast-1:123456789012:test" }
  }
  mock_resource "aws_glue_catalog_table" {
    defaults = { arn = "arn:aws:glue:ap-northeast-1:123456789012:test" }
  }
  mock_resource "aws_sns_topic" {
    defaults = { arn = "arn:aws:sns:ap-northeast-1:123456789012:test" }
  }
  mock_resource "aws_kms_key" {
    defaults = { arn = "arn:aws:kms:ap-northeast-1:123456789012:key/11111111-1111-1111-1111-111111111111" }
  }
}

variables {
  source_bucket_name = "example-test-data"
  source_kms_key_arn = "arn:aws:kms:ap-northeast-1:123456789012:key/00000000-0000-0000-0000-000000000000"
}

run "encrypt_results_and_notifications" {
  command = plan
  assert {
    condition = (
      aws_athena_workgroup.healthinfo.configuration[0].bytes_scanned_cutoff_per_query == 104857600 &&
      aws_cloudwatch_log_group.step_functions.retention_in_days == 1
    )
    error_message = "dev の既定値は 1 クエリ 100 MiB、ログ保管 1 日です。"
  }
  assert {
    condition = (
      aws_athena_workgroup.healthinfo.configuration[0].enforce_workgroup_configuration &&
      aws_athena_workgroup.healthinfo.configuration[0].result_configuration[0].encryption_configuration[0].encryption_option == "SSE_KMS" &&
      aws_athena_workgroup.healthinfo.configuration[0].result_configuration[0].encryption_configuration[0].kms_key_arn == var.source_kms_key_arn &&
      aws_sns_topic.healthinfo_analysis.kms_master_key_id == aws_kms_key.notifications.arn &&
      aws_kms_key.notifications.enable_key_rotation
    )
    error_message = "Athena は共用データの鍵、SNS は通知用の鍵を使用してください。"
  }
  assert {
    condition = alltrue([for sid, key in {
      UseAnalysisDataKey = var.source_kms_key_arn
      UseNotificationKey = aws_kms_key.notifications.arn
      } : one([for s in jsondecode(aws_iam_role_policy.step_functions_policy.policy).Statement :
        s.Resource if s.Sid == sid
      ]) == key
    ])
    error_message = "分析ロールの鍵の範囲を確認してください。"
  }
}

run "reject_wildcard_key" {
  command = plan
  variables {
    source_kms_key_arn = "*"
  }
  plan_options {
    target = [aws_athena_workgroup.healthinfo]
  }
  expect_failures = [var.source_kms_key_arn]
}
