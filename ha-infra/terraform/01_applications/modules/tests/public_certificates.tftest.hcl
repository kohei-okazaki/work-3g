# 既存の AWS リソースや State に接続せず、両リージョンを独立したモックで検証する。
mock_provider "aws" {
  mock_data "aws_region" {
    defaults = { region = "ap-northeast-1" }
  }

  mock_data "aws_route53_zone" {
    defaults = { name = "example.com.", private_zone = false }
  }

  mock_resource "aws_acm_certificate" {
    defaults = {
      arn = "arn:aws:acm:ap-northeast-1:123456789012:certificate/11111111-1111-1111-1111-111111111111"
      domain_validation_options = [
        for host in ["dashboard", "root-api", "api"] : {
          domain_name           = "${host}.dev.example.com"
          resource_record_name  = "_proof.${host}.dev.example.com."
          resource_record_type  = "CNAME"
          resource_record_value = "_${host}.acm-validations.aws."
        }
      ]
    }
  }
}

mock_provider "aws" {
  alias = "us_east_1"

  mock_data "aws_region" {
    defaults = { region = "us-east-1" }
  }

  mock_resource "aws_acm_certificate" {
    defaults = {
      arn = "arn:aws:acm:us-east-1:123456789012:certificate/22222222-2222-2222-2222-222222222222"
      domain_validation_options = [{
        domain_name           = "root.dev.example.com"
        resource_record_name  = "_proof.root.dev.example.com."
        resource_record_type  = "CNAME"
        resource_record_value = "_root.acm-validations.aws."
      }]
    }
  }
}

variables {
  https_egress_cidrs         = { ecs = ["192.0.2.0/28"], java = [], bastion = [] }
  public_zone_id             = "ZEXAMPLE"
  environment_domain         = "dev.example.com"
  enable_public_certificates = true
}

run "no_public_configuration" {
  command = plan
  variables {
    public_zone_id             = ""
    environment_domain         = ""
    enable_public_certificates = false
  }
  plan_options {
    target = [aws_acm_certificate_validation.alb, aws_acm_certificate_validation.cloudfront]
  }

  assert {
    condition = (
      length(data.aws_route53_zone.public) == 0 && length(output.public_fqdns) == 0 &&
      length(aws_acm_certificate.alb) == 0 && length(aws_acm_certificate.cloudfront) == 0 &&
      length(aws_route53_record.validation) == 0 &&
      output.alb_certificate_arn == null && output.cloudfront_certificate_arn == null
    )
    error_message = "未設定時は公開ゾーンを検索せず、証明書や検証レコードも作りません。"
  }
}

run "names_only" {
  command = plan
  variables {
    enable_public_certificates = false
  }
  plan_options {
    target = [aws_acm_certificate_validation.alb, aws_acm_certificate_validation.cloudfront]
  }

  assert {
    condition = (
      length(output.public_fqdns) == 4 && length(data.aws_route53_zone.public) == 0 &&
      length(aws_acm_certificate.alb) == 0 && length(aws_acm_certificate.cloudfront) == 0 &&
      length(aws_route53_record.validation) == 0 &&
      output.alb_certificate_arn == null && output.cloudfront_certificate_arn == null
    )
    error_message = "ドメインを指定しても有効化するまで証明書は発行しません。"
  }
}

run "plan_before_acm_returns_record_names" {
  command = plan
  plan_options {
    target = [aws_acm_certificate_validation.alb, aws_acm_certificate_validation.cloudfront]
  }

  assert {
    condition = (
      length(aws_route53_record.validation) == 4 &&
      aws_acm_certificate.alb[0].domain_name == "dashboard.dev.example.com" &&
      aws_acm_certificate.alb[0].subject_alternative_names == toset(["api.dev.example.com", "root-api.dev.example.com"]) &&
      aws_acm_certificate.cloudfront[0].domain_name == "root.dev.example.com" &&
      aws_acm_certificate.alb[0].validation_method == "DNS" &&
      aws_acm_certificate.cloudfront[0].validation_method == "DNS"
    )
    error_message = "ACM の応答前に 4 名分を計画でき、ALB 用の任意 API も証明書に含めます。"
  }
}

run "issue_without_alb" {
  command = apply
  plan_options {
    target = [aws_acm_certificate_validation.alb, aws_acm_certificate_validation.cloudfront]
  }

  assert {
    condition = (
      output.public_fqdns.dashboard == "dashboard.dev.example.com" &&
      output.public_fqdns.api == "api.dev.example.com" &&
      output.public_fqdns.root_api == "root-api.dev.example.com" &&
      output.public_fqdns.root_front == "root.dev.example.com" &&
      startswith(output.alb_certificate_arn, "arn:aws:acm:ap-northeast-1:") &&
      startswith(output.cloudfront_certificate_arn, "arn:aws:acm:us-east-1:") &&
      output.alb_certificate_arn == aws_acm_certificate_validation.alb[0].certificate_arn &&
      output.cloudfront_certificate_arn == aws_acm_certificate_validation.cloudfront[0].certificate_arn
    )
    error_message = "ALB なしで各リージョンの検証後 ARN と公開名を取得できる必要があります。"
  }

  assert {
    condition = alltrue([
      for domain, record in aws_route53_record.validation :
      record.zone_id == var.public_zone_id && record.type == "CNAME" && !record.allow_overwrite &&
      record.name == "_proof.${domain}" && record.records == toset(["_${split(".", domain)[0]}.acm-validations.aws"])
    ])
    error_message = "指定された既存ゾーンに検証 CNAME だけを登録し、既存のレコードは上書きしません。"
  }
}

run "reuse_both_certificates" {
  command = plan
  variables {
    existing_alb_certificate_arn        = "arn:aws:acm:ap-northeast-1:123456789012:certificate/33333333-3333-3333-3333-333333333333"
    existing_cloudfront_certificate_arn = "arn:aws:acm:us-east-1:123456789012:certificate/44444444-4444-4444-4444-444444444444"
  }
  plan_options {
    target = [aws_acm_certificate_validation.alb, aws_acm_certificate_validation.cloudfront]
  }

  assert {
    condition = (
      output.alb_certificate_arn == var.existing_alb_certificate_arn &&
      output.cloudfront_certificate_arn == var.existing_cloudfront_certificate_arn &&
      length(aws_acm_certificate.alb) == 0 && length(aws_acm_certificate.cloudfront) == 0 &&
      length(aws_acm_certificate_validation.alb) == 0 && length(aws_acm_certificate_validation.cloudfront) == 0 &&
      length(aws_route53_record.validation) == 0
    )
    error_message = "既存 ARN を指定した側では証明書や検証レコードを新規管理しません。"
  }
}

run "issue_only_cloudfront" {
  command = plan
  variables {
    existing_alb_certificate_arn = "arn:aws:acm:ap-northeast-1:123456789012:certificate/33333333-3333-3333-3333-333333333333"
  }
  plan_options {
    target = [aws_acm_certificate_validation.alb, aws_acm_certificate_validation.cloudfront]
  }

  assert {
    condition = (
      length(aws_acm_certificate.alb) == 0 && length(aws_acm_certificate.cloudfront) == 1 &&
      keys(aws_route53_record.validation) == ["root.dev.example.com"]
    )
    error_message = "ALB 用 ARN だけが既存なら管理画面だけを発行します。"
  }
}

run "reject_missing_domain_and_zone" {
  command = plan
  variables {
    public_zone_id     = ""
    environment_domain = ""
  }
  plan_options {
    target = [aws_acm_certificate_validation.alb, aws_acm_certificate_validation.cloudfront]
  }
  expect_failures = [var.enable_public_certificates]
}

run "reject_arn_when_disabled" {
  command = plan
  variables {
    enable_public_certificates   = false
    existing_alb_certificate_arn = "arn:aws:acm:ap-northeast-1:123456789012:certificate/33333333-3333-3333-3333-333333333333"
  }
  plan_options {
    target = [aws_acm_certificate_validation.alb, aws_acm_certificate_validation.cloudfront]
  }
  expect_failures = [var.enable_public_certificates]
}

run "reject_zone_without_domain" {
  command = plan
  variables {
    enable_public_certificates = false
    environment_domain         = ""
  }
  plan_options {
    target = [aws_acm_certificate_validation.alb, aws_acm_certificate_validation.cloudfront]
  }
  expect_failures = [var.environment_domain]
}

run "reject_invalid_domain" {
  command = plan
  variables {
    environment_domain = "https://dev.example.com/"
  }
  plan_options {
    target = [aws_acm_certificate_validation.alb, aws_acm_certificate_validation.cloudfront]
  }
  expect_failures = [var.environment_domain]
}

run "reject_unrelated_zone" {
  command = plan
  variables {
    environment_domain = "notexample.com"
  }
  plan_options {
    target = [aws_acm_certificate_validation.alb, aws_acm_certificate_validation.cloudfront]
  }
  expect_failures = [data.aws_route53_zone.public]
}

run "reject_incorrect_default_region" {
  command = plan
  override_data {
    target = data.aws_region.current
    values = { region = "us-west-2" }
  }
  plan_options {
    target = [aws_acm_certificate_validation.alb, aws_acm_certificate_validation.cloudfront]
  }
  expect_failures = [data.aws_route53_zone.public]
}

run "reject_incorrect_alias_region" {
  command = plan
  override_data {
    target = data.aws_region.cloudfront
    values = { region = "ap-northeast-1" }
  }
  plan_options {
    target = [aws_acm_certificate_validation.alb, aws_acm_certificate_validation.cloudfront]
  }
  expect_failures = [data.aws_route53_zone.public]
}

run "reject_wrong_alb_arn_region" {
  command = plan
  variables {
    existing_alb_certificate_arn = "arn:aws:acm:us-east-1:123456789012:certificate/33333333-3333-3333-3333-333333333333"
  }
  plan_options {
    target = [aws_acm_certificate_validation.alb, aws_acm_certificate_validation.cloudfront]
  }
  expect_failures = [var.existing_alb_certificate_arn]
}

run "reject_wrong_cloudfront_arn_region" {
  command = plan
  variables {
    existing_cloudfront_certificate_arn = "arn:aws:acm:ap-northeast-1:123456789012:certificate/44444444-4444-4444-4444-444444444444"
  }
  plan_options {
    target = [aws_acm_certificate_validation.alb, aws_acm_certificate_validation.cloudfront]
  }
  expect_failures = [var.existing_cloudfront_certificate_arn]
}

run "shared_validation_cname" {
  command   = apply
  state_key = "shared"
  plan_options {
    target = [aws_acm_certificate_validation.alb, aws_acm_certificate_validation.cloudfront]
  }
  # リージョンをまたいで同じ dashboard の検証情報が返る場合を再現する。
  override_resource {
    target = aws_acm_certificate.cloudfront[0]
    values = {
      arn = "arn:aws:acm:us-east-1:123456789012:certificate/22222222-2222-2222-2222-222222222222"
      domain_validation_options = [
        for host in ["root", "dashboard"] : {
          domain_name           = "${host}.dev.example.com"
          resource_record_name  = "_proof.${host}.dev.example.com"
          resource_record_type  = "CNAME"
          resource_record_value = "_${host}.acm-validations.aws"
        }
      ]
    }
  }
  assert {
    condition = (
      length(aws_route53_record.validation) == 4 &&
      aws_route53_record.validation["dashboard.dev.example.com"].records == toset(["_dashboard.acm-validations.aws"])
    )
    error_message = "両リージョンから同じ CNAME が返っても 1 件だけ管理します。"
  }
}

run "conflicting_validation_cname" {
  command   = apply
  state_key = "conflicting"
  plan_options {
    target = [aws_acm_certificate_validation.alb, aws_acm_certificate_validation.cloudfront]
  }
  # リージョンをまたいで同じ dashboard の検証情報が返る場合を再現する。
  override_resource {
    target = aws_acm_certificate.cloudfront[0]
    values = {
      arn = "arn:aws:acm:us-east-1:123456789012:certificate/22222222-2222-2222-2222-222222222222"
      domain_validation_options = [
        for host in ["root", "dashboard"] : {
          domain_name           = "${host}.dev.example.com"
          resource_record_name  = "_proof.${host}.dev.example.com"
          resource_record_type  = "CNAME"
          resource_record_value = "_${host}.other.acm-validations.aws"
        }
      ]
    }
  }
  expect_failures = [aws_route53_record.validation["dashboard.dev.example.com"]]
}
