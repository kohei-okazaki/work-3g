# バックエンドから隔離したコピーで実行する。作成・置換はモックの中だけで行う。
mock_provider "aws" {
  alias = "us_east_1"
}

mock_provider "aws" {
  mock_data "aws_availability_zones" {
    defaults = { names = ["ap-northeast-1a", "ap-northeast-1c"] }
  }
  mock_data "aws_region" {
    defaults = { region = "ap-northeast-1" }
  }
}

variables {
  app_env = "dev"
  https_egress_cidrs = {
    ecs     = ["192.0.2.0/28"]
    java    = []
    bastion = ["203.0.113.0/28"]
  }
}

run "create_disposable_stack" {
  command = apply
  plan_options {
    target = [aws_db_instance.database, aws_kms_key.app_data, aws_s3_bucket.app_data]
  }

  assert {
    condition     = !aws_s3_bucket.app_data.force_destroy
    error_message = "明示的に許可するまで S3 の中身は自動削除しません。"
  }

  assert {
    condition = (
      aws_db_instance.database.storage_encrypted &&
      aws_db_instance.database.skip_final_snapshot &&
      aws_db_instance.database.delete_automated_backups &&
      !aws_db_instance.database.deletion_protection &&
      aws_db_instance.database.backup_retention_period == 0
    )
    error_message = "dev は暗号化し、削除時に自動バックアップや最終スナップショットを残さない設定にします。"
  }
}

run "allow_dev_replacement" {
  command = plan
  plan_options {
    target  = [aws_db_instance.database, aws_kms_key.app_data]
    replace = [aws_db_instance.database, aws_kms_key.app_data]
  }
}

run "allow_dev_bucket_cleanup" {
  command = plan
  variables {
    allow_dev_bucket_cleanup = true
  }
  plan_options {
    target = [aws_s3_bucket.app_data]
  }
  assert {
    condition     = aws_s3_bucket.app_data.force_destroy
    error_message = "明示的に許可した dev では共用 S3 の内容も削除できます。"
  }
}

run "reject_non_dev_cleanup" {
  command = plan
  variables {
    app_env                  = "prd"
    allow_dev_bucket_cleanup = true
  }
  plan_options {
    target = [aws_s3_bucket.app_data]
  }
  expect_failures = [var.allow_dev_bucket_cleanup]
}

run "no_idle_bastion" {
  command = plan
  variables {
    https_egress_cidrs = {
      ecs     = ["192.0.2.0/28"]
      java    = []
      bastion = []
    }
  }
  plan_options {
    target = [
      aws_instance.bastion, aws_security_group_rule.bastion_ssh,
      aws_security_group_rule.db_from_bastion, aws_iam_role_policy_attachment.bastion_ssm
    ]
  }
  assert {
    condition = (
      length(aws_instance.bastion) == 0 && length(aws_security_group.bastion) == 0 &&
      length(aws_security_group_rule.bastion_ssh) == 0 && length(aws_security_group_rule.db_from_bastion) == 0 &&
      length(aws_iam_role.bastion_role) == 0 && length(aws_iam_instance_profile.bastion) == 0 &&
      length(aws_iam_role_policy_attachment.bastion_ssm) == 0 && length(data.aws_ssm_parameter.bastion_ami) == 0
    )
    error_message = "踏み台を使わない構成で専用リソースを作らないでください。"
  }
}

run "bastion_needs_ssm_egress" {
  command = plan
  variables {
    enable_bastion = true
    https_egress_cidrs = {
      ecs     = ["192.0.2.0/28"]
      java    = []
      bastion = []
    }
  }
  plan_options {
    target = [aws_security_group.bastion]
  }
  expect_failures = [var.https_egress_cidrs]
}
