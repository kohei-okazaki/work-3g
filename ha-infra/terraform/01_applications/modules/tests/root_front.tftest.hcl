# 既存 ACM 利用の配信設定を検証する。新規発行と ALB 停止は public_alb で確認する。
mock_provider "aws" {
  alias = "us_east_1"
  mock_data "aws_region" {
    defaults = { region = "us-east-1" }
  }
}

mock_provider "aws" {
  mock_data "aws_region" {
    defaults = { region = "ap-northeast-1" }
  }
  mock_data "aws_route53_zone" {
    defaults = { name = "example.com.", private_zone = false }
  }
  mock_data "aws_partition" {
    defaults = { partition = "aws" }
  }
  mock_data "aws_caller_identity" {
    defaults = { account_id = "123456789012" }
  }
  mock_resource "aws_s3_bucket" {
    defaults = {
      id                          = "test-root-front"
      arn                         = "arn:aws:s3:::test-root-front"
      bucket_regional_domain_name = "test-root-front.s3.ap-northeast-1.amazonaws.com"
    }
  }
  mock_resource "aws_kms_key" {
    defaults = { arn = "arn:aws:kms:ap-northeast-1:123456789012:key/11111111-1111-1111-1111-111111111111" }
  }
  mock_resource "aws_cloudfront_function" {
    defaults = { arn = "arn:aws:cloudfront::123456789012:function/root-front" }
  }
  mock_resource "aws_cloudfront_distribution" {
    defaults = {
      id             = "EDISTRIBUTION"
      arn            = "arn:aws:cloudfront::123456789012:distribution/EDISTRIBUTION"
      domain_name    = "example.cloudfront.net"
      hosted_zone_id = "ZCLOUDFRONT"
    }
  }
}

variables {
  https_egress_cidrs                  = { ecs = ["192.0.2.0/28"], java = [], bastion = [] }
  public_zone_id                      = "ZEXAMPLE"
  environment_domain                  = "dev.example.com"
  enable_public_certificates          = true
  existing_alb_certificate_arn        = "arn:aws:acm:ap-northeast-1:123456789012:certificate/11111111-1111-1111-1111-111111111111"
  existing_cloudfront_certificate_arn = "arn:aws:acm:us-east-1:123456789012:certificate/22222222-2222-2222-2222-222222222222"
}

run "disabled_by_default" {
  command = plan
  variables {
    publish_root_front_dns = true
  }
  plan_options {
    target = [aws_route53_record.root_front, aws_s3_bucket_policy.root_front, aws_kms_key_policy.root_front]
  }
  assert {
    condition = (
      length(aws_cloudfront_distribution.root_front) + length(aws_cloudfront_origin_access_control.root_front) +
      length(aws_s3_bucket.root_front) + length(aws_kms_key.root_front) + length(aws_route53_record.root_front) == 0
    )
    error_message = "証明書と DNS 指定だけでは静的配信用の資源を作成しません。"
  }
}

run "private_origin" {
  command = apply
  variables {
    enable_root_front = true
  }
  plan_options {
    target = [aws_route53_record.root_front, aws_s3_bucket_policy.root_front, aws_kms_key_policy.root_front]
  }
  assert {
    condition = (
      length(aws_route53_record.root_front) == 0 &&
      !aws_s3_bucket.root_front[0].force_destroy &&
      aws_s3_bucket_ownership_controls.root_front[0].rule[0].object_ownership == "BucketOwnerEnforced" &&
      aws_s3_bucket_versioning.root_front[0].versioning_configuration[0].status == "Enabled" &&
      aws_s3_bucket_public_access_block.root_front[0].block_public_acls &&
      aws_s3_bucket_public_access_block.root_front[0].ignore_public_acls &&
      aws_s3_bucket_public_access_block.root_front[0].block_public_policy &&
      aws_s3_bucket_public_access_block.root_front[0].restrict_public_buckets &&
      aws_kms_key.root_front[0].enable_key_rotation &&
      one(aws_s3_bucket_server_side_encryption_configuration.root_front[0].rule).apply_server_side_encryption_by_default[0].kms_master_key_id == aws_kms_key.root_front[0].arn
    )
    error_message = "非公開の専用 S3 を ACL 無効・版管理・専用鍵で準備し、公開前は Alias を作成しません。"
  }
  assert {
    condition = (
      one(aws_cloudfront_distribution.root_front[0].origin).domain_name == "test-root-front.s3.ap-northeast-1.amazonaws.com" &&
      one(aws_cloudfront_distribution.root_front[0].origin).origin_access_control_id == aws_cloudfront_origin_access_control.root_front[0].id &&
      aws_cloudfront_origin_access_control.root_front[0].origin_access_control_origin_type == "s3" &&
      aws_cloudfront_origin_access_control.root_front[0].signing_behavior == "always" &&
      aws_cloudfront_origin_access_control.root_front[0].signing_protocol == "sigv4"
    )
    error_message = "S3 REST オリジンへは OAC で常に署名してください。"
  }
  assert {
    condition = (
      length(jsondecode(aws_s3_bucket_policy.root_front[0].policy).Statement) == 2 &&
      jsondecode(aws_s3_bucket_policy.root_front[0].policy).Statement[0].Effect == "Allow" &&
      jsondecode(aws_s3_bucket_policy.root_front[0].policy).Statement[0].Action == "s3:GetObject" &&
      jsondecode(aws_s3_bucket_policy.root_front[0].policy).Statement[1].Effect == "Deny" &&
      jsondecode(aws_s3_bucket_policy.root_front[0].policy).Statement[1].Condition.Bool["aws:SecureTransport"] == "false" &&
      jsondecode(aws_kms_key_policy.root_front[0].policy).Statement[1].Action == "kms:Decrypt" &&
      alltrue([for grant in [
        jsondecode(aws_s3_bucket_policy.root_front[0].policy).Statement[0],
        jsondecode(aws_kms_key_policy.root_front[0].policy).Statement[1]
        ] : grant.Principal == { Service = "cloudfront.amazonaws.com" } &&
        grant.Condition.StringEquals["AWS:SourceArn"] == aws_cloudfront_distribution.root_front[0].arn
      ]) &&
      alltrue([for object in jsondecode(aws_s3_bucket_policy.root_front[0].policy).Statement[0].Resource :
        startswith(object, "arn:aws:s3:::test-root-front/") && !endswith(object, "test-root-front/*")
      ])
    )
    error_message = "対象 Distribution に配布オブジェクトの取得と復号だけを許可し、平文通信を拒否してください。"
  }
}

run "publish_root_front" {
  command = apply
  variables {
    enable_root_front      = true
    publish_root_front_dns = true
  }
  plan_options {
    target = [aws_route53_record.root_front]
  }
  assert {
    condition = (
      aws_cloudfront_distribution.root_front[0].aliases == toset(["root.dev.example.com"]) &&
      aws_cloudfront_distribution.root_front[0].viewer_certificate[0].acm_certificate_arn == var.existing_cloudfront_certificate_arn &&
      aws_cloudfront_distribution.root_front[0].viewer_certificate[0].minimum_protocol_version == "TLSv1.2_2021" &&
      keys(aws_route53_record.root_front) == ["A", "AAAA"] &&
      alltrue([for type, record in aws_route53_record.root_front :
        record.type == type && record.zone_id == "ZEXAMPLE" && record.name == "root.dev.example.com" &&
        !record.allow_overwrite && one(record.alias).name == "example.cloudfront.net" &&
        one(record.alias).zone_id == "ZCLOUDFRONT" && !one(record.alias).evaluate_target_health
      ])
    )
    error_message = "米国東部の証明書と管理画面専用の A / AAAA Alias を設定してください。"
  }
  assert {
    condition = (
      length(aws_cloudfront_distribution.root_front[0].custom_error_response) == 0 &&
      aws_cloudfront_distribution.root_front[0].default_root_object == "index.html" &&
      aws_cloudfront_distribution.root_front[0].default_cache_behavior[0].cache_policy_id == local.root_front_cache.mutable &&
      [for b in aws_cloudfront_distribution.root_front[0].ordered_cache_behavior : b.path_pattern] == ["/_nuxt/builds/*", "/_nuxt/*"] &&
      [for b in aws_cloudfront_distribution.root_front[0].ordered_cache_behavior : b.cache_policy_id] == [local.root_front_cache.mutable, local.root_front_cache.assets] &&
      alltrue([for b in concat(aws_cloudfront_distribution.root_front[0].default_cache_behavior, aws_cloudfront_distribution.root_front[0].ordered_cache_behavior) :
        b.viewer_protocol_policy == "redirect-to-https" && toset(b.allowed_methods) == toset(["GET", "HEAD"]) &&
        one(b.function_association).event_type == "viewer-request" &&
        one(b.function_association).function_arn == aws_cloudfront_function.root_front[0].arn &&
        b.response_headers_policy_id == aws_cloudfront_response_headers_policy.root_front[b.cache_policy_id == local.root_front_cache.assets ? "assets" : "mutable"].id
      ])
    )
    error_message = "全経路を HTTPS に転送し、HTML とマニフェストをハッシュ付き資材と区別し、エラーは変換しません。"
  }
  assert {
    condition = alltrue([for key, policy in aws_cloudfront_response_headers_policy.root_front :
      policy.security_headers_config[0].strict_transport_security[0].access_control_max_age_sec > 0 &&
      !policy.security_headers_config[0].strict_transport_security[0].include_subdomains &&
      policy.security_headers_config[0].content_type_options[0].override &&
      policy.security_headers_config[0].frame_options[0].frame_option == "DENY" &&
      policy.security_headers_config[0].referrer_policy[0].referrer_policy == "no-referrer" &&
      one(policy.custom_headers_config[0].items).value == (key == "assets" ? "public, max-age=31536000, immutable" : "no-store")
    ])
    error_message = "配信経路ごとにセキュリティヘッダーとブラウザーのキャッシュ制御を設定してください。"
  }
}

run "reject_without_certificates" {
  command = plan
  variables {
    enable_root_front                   = true
    enable_public_certificates          = false
    existing_alb_certificate_arn        = ""
    existing_cloudfront_certificate_arn = ""
  }
  plan_options {
    target = [aws_cloudfront_distribution.root_front]
  }
  expect_failures = [var.enable_root_front]
}

run "reject_mismatched_origin" {
  command = plan
  variables {
    enable_root_front = true
    root_front_url    = "https://wrong.example.com"
  }
  plan_options {
    target = [aws_cloudfront_function.root_front]
  }
  expect_failures = [var.root_front_url]
}
