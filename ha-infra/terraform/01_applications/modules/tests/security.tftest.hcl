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
  mock_data "aws_partition" {
    defaults = { partition = "aws" }
  }
  mock_data "aws_caller_identity" {
    defaults = { account_id = "123456789012" }
  }
  mock_data "aws_iam_policy_document" {
    defaults = { json = "{\"Version\":\"2012-10-17\",\"Statement\":[]}" }
  }
  mock_resource "aws_iam_role" {
    defaults = { arn = "arn:aws:iam::123456789012:role/example" }
  }
  mock_resource "aws_service_discovery_service" {
    defaults = { arn = "arn:aws:servicediscovery:ap-northeast-1:123456789012:service/srv-example" }
  }
  mock_resource "aws_ecs_task_definition" {
    defaults = { arn = "arn:aws:ecs:ap-northeast-1:123456789012:task-definition/example:1" }
  }
  mock_resource "aws_s3_bucket" {
    defaults = { arn = "arn:aws:s3:ap-northeast-1:123456789012:test" }
  }
  mock_resource "aws_sqs_queue" {
    defaults = { arn = "arn:aws:sqs:ap-northeast-1:123456789012:test" }
  }
  mock_resource "aws_kms_key" {
    defaults = { arn = "arn:aws:kms:ap-northeast-1:123456789012:key/00000000-0000-0000-0000-000000000000" }
  }
  mock_resource "aws_ecr_repository" {
    defaults = { repository_url = "registry.example/test" }
  }
  mock_data "aws_ecs_service" {
    defaults = { task_definition = "family:7" }
  }
  mock_data "aws_ecs_task_definition" {
    defaults = {
      container_definitions = <<-JSON
        [
          {"name":"ApiContainer","image":"registry.example/test:dev-api"},
          {"name":"DashboardContainer","image":"registry.example/test:dev-dashboard"},
          {"name":"RootApiContainer","image":"registry.example/test:dev-root-api"},
          {"name":"TrackContainer","image":"registry.example/test:dev-track"}
        ]
      JSON
    }
  }
}

variables {
  https_egress_cidrs = {
    ecs     = ["192.0.2.0/28"]
    java    = []
    bastion = ["203.0.113.0/28"]
  }
  image_tag = "dev-batch"
}

# AWS モック内で新規作成、削除許可の反映、DB 設定後の通常更新、テスト終了時の削除を確認する。
run "bootstrap" {
  command = apply
  variables {
    bootstrap_ecs_services = true
    enable_bastion         = true
  }
  assert {
    condition = (
      length(aws_instance.bastion) == 1 && output.bastion_instance_id != null &&
      !aws_s3_bucket.app_data.force_destroy && output.analytics_inputs.source_kms_key_arn == aws_kms_key.app_data.arn
    )
    error_message = "初期設定用の踏み台と共用 S3 を作成し、今回の鍵を分析基盤へ渡してください。"
  }
  assert {
    condition = alltrue([
      for service in [aws_ecs_service.api, aws_ecs_service.dashboard, aws_ecs_service.root_api, aws_ecs_service.track] :
      service.desired_count == 0
    ])
    error_message = "新規作成時は Fargate タスクを起動しません。"
  }
  assert {
    condition     = length(data.aws_ecs_service.deployed) == 0 && local.api_image_uri == "registry.example/test:dev"
    error_message = "初回は既存サービスを参照しません。"
  }
  assert {
    condition = (
      length(data.aws_route53_zone.public) == 0 && length(aws_route53_record.validation) == 0 &&
      length(aws_acm_certificate.alb) == 0 && length(aws_acm_certificate.cloudfront) == 0 &&
      output.alb_certificate_arn == null && output.cloudfront_certificate_arn == null
    )
    error_message = "既存の入力だけでは公開証明書の作成や DNS の変更を行いません。"
  }
}

run "secure_defaults" {
  command = apply
  variables {
    enable_bastion           = true
    allow_dev_bucket_cleanup = true
  }
  assert {
    condition     = aws_s3_bucket.app_data.force_destroy
    error_message = "削除を許可した設定が共用 S3 に反映されていません。"
  }
  assert {
    condition = alltrue([
      for repo in [
        aws_ecr_repository.api, aws_ecr_repository.dashboard, aws_ecr_repository.batch,
        aws_ecr_repository.root_api, aws_ecr_repository.track
      ] : repo.image_tag_mutability == "IMMUTABLE" && repo.image_scanning_configuration[0].scan_on_push
    ])
    error_message = "全リポジトリで push 時の検査とタグの上書き禁止が必要です。"
  }

  assert {
    condition = (
      alltrue([for subnet in aws_subnet.public : !subnet.map_public_ip_on_launch]) &&
      aws_instance.bastion[0].associate_public_ip_address && aws_instance.bastion[0].root_block_device[0].encrypted &&
      aws_instance.bastion[0].root_block_device[0].delete_on_termination &&
      aws_db_instance.database.storage_encrypted
    )
    error_message = "自動 IP 付与を止め、踏み台と DB を暗号化してください。"
  }

  assert {
    condition = (
      aws_kms_key.app_data.enable_key_rotation &&
      one(aws_s3_bucket_server_side_encryption_configuration.app_data.rule).apply_server_side_encryption_by_default[0].kms_master_key_id == aws_kms_key.app_data.arn &&
      alltrue([for p in [aws_iam_role_policy.batch_task_aws_access_policy, aws_iam_role_policy.root_api_task_aws_access_policy] :
        contains(jsondecode(p.policy).Statement, jsondecode(jsonencode(local.app_data_key_access)))
      ])
    )
    error_message = "共用 S3 の鍵と利用ロールの権限を確認してください。"
  }
}

run "deployed_images" {
  command = apply
  variables {
    dashboard_desired_count  = 1
    api_desired_count        = 1
    allow_dev_bucket_cleanup = true
  }
  assert {
    condition = (
      length(aws_instance.bastion) == 0 && output.bastion_instance_id == null && output.bastion_ssm_command == null &&
      aws_ecs_service.dashboard.desired_count == 1 && aws_ecs_service.api.desired_count == 1 &&
      aws_ecs_service.root_api.desired_count == 0 && aws_ecs_service.track.desired_count == 0 &&
      output.analytics_inputs.source_kms_key_arn == run.bootstrap.analytics_inputs.source_kms_key_arn
    )
    error_message = "初期設定後は踏み台を解放し、指定したサービスだけ起動して共用 S3 の鍵を維持してください。"
  }
  assert {
    condition = (
      local.api_image_uri == "registry.example/test:dev-api" &&
      local.dashboard_image_uri == "registry.example/test:dev-dashboard" &&
      local.root_api_image_uri == "registry.example/test:dev-root-api" &&
      local.track_image_uri == "registry.example/test:dev-track" &&
      local.batch_image_uri == "registry.example/test:dev-batch"
    )
    error_message = "常駐サービスの配布済みタグと Batch の指定タグを維持してください。"
  }
}

run "reject_other_repository" {
  command = plan
  override_data {
    target = data.aws_ecs_task_definition.deployed["ha-api"]
    values = {
      container_definitions = "[{\"name\":\"ApiContainer\",\"image\":\"registry.example/other:dev\"}]"
    }
  }
  plan_options {
    target = [aws_ecs_task_definition.api]
  }
  expect_failures = [aws_ecs_task_definition.api]
}

run "reject_running_bootstrap" {
  command = plan
  variables {
    bootstrap_ecs_services = true
    api_desired_count      = 1
  }
  plan_options {
    target = [data.aws_ecs_service.deployed]
  }
  expect_failures = [var.bootstrap_ecs_services]
}
