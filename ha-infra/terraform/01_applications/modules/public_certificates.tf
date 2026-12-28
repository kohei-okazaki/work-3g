locals {
  public_fqdns = var.environment_domain == "" ? {} : {
    dashboard  = "dashboard.${var.environment_domain}"
    root_api   = "root-api.${var.environment_domain}"
    api        = "api.${var.environment_domain}"
    root_front = "root.${var.environment_domain}"
  }

  certificates_enabled = var.enable_public_certificates && var.environment_domain != "" && var.public_zone_id != ""
  issue_alb            = local.certificates_enabled && var.existing_alb_certificate_arn == ""
  issue_cloudfront     = local.certificates_enabled && var.existing_cloudfront_certificate_arn == ""
}

data "aws_region" "cloudfront" {
  count    = local.certificates_enabled ? 1 : 0
  provider = aws.us_east_1
}

# zone_id で参照すると他のフィルターは適用されないため、取得したゾーンを検証する。
data "aws_route53_zone" "public" {
  count        = local.certificates_enabled ? 1 : 0
  zone_id      = var.public_zone_id
  private_zone = false

  lifecycle {
    precondition {
      condition     = data.aws_region.current.region == "ap-northeast-1" && data.aws_region.cloudfront[0].region == "us-east-1"
      error_message = "ALB 用 Provider は ap-northeast-1、CloudFront 用 Provider は us-east-1 にしてください。"
    }

    postcondition {
      condition = !self.private_zone && (
        var.environment_domain == trimsuffix(self.name, ".") ||
        endswith(var.environment_domain, ".${trimsuffix(self.name, ".")}")
      )
      error_message = "public_zone_id には environment_domain またはその親の公開ホストゾーンを指定してください。"
    }
  }
}

resource "aws_acm_certificate" "alb" {
  count = local.issue_alb ? 1 : 0

  domain_name               = local.public_fqdns.dashboard
  subject_alternative_names = [local.public_fqdns.root_api, local.public_fqdns.api]
  validation_method         = "DNS"

  depends_on = [data.aws_route53_zone.public]

  lifecycle {
    create_before_destroy = true
  }
}

resource "aws_acm_certificate" "cloudfront" {
  count    = local.issue_cloudfront ? 1 : 0
  provider = aws.us_east_1

  domain_name       = local.public_fqdns.root_front
  validation_method = "DNS"

  depends_on = [data.aws_route53_zone.public]

  lifecycle {
    create_before_destroy = true
  }
}

locals {
  # ACM が生成するレコード名は初回 plan では未確定。要求した名前をキーにする。
  alb_domains        = local.issue_alb ? [local.public_fqdns.dashboard, local.public_fqdns.root_api, local.public_fqdns.api] : []
  cloudfront_domains = local.issue_cloudfront ? [local.public_fqdns.root_front] : []
  validation_domains = toset(concat(local.alb_domains, local.cloudfront_domains))
  validation_options = concat(
    local.issue_alb ? tolist(aws_acm_certificate.alb[0].domain_validation_options) : [],
    local.issue_cloudfront ? tolist(aws_acm_certificate.cloudfront[0].domain_validation_options) : []
  )

  # 同じドメインの検証情報が複数あっても、名前と値が一致する CNAME は一つだけ管理する。
  validation_records = {
    for domain in local.validation_domains : domain => distinct([
      for option in local.validation_options : {
        name  = trimsuffix(lower(option.resource_record_name), ".")
        value = trimsuffix(lower(option.resource_record_value), ".")
      } if option.domain_name == domain && option.resource_record_type == "CNAME"
    ])
  }
}

resource "aws_route53_record" "validation" {
  for_each = local.validation_records

  zone_id         = data.aws_route53_zone.public[0].zone_id
  name            = each.value[0].name
  type            = "CNAME"
  ttl             = 300
  records         = [each.value[0].value]
  allow_overwrite = false

  lifecycle {
    precondition {
      condition = length(each.value) == 1 && alltrue([
        for record in each.value : endswith(record.name, ".${each.key}")
      ])
      error_message = "${each.key} の ACM 検証 CNAME が取得できないか、名前または値が競合しています。"
    }
  }
}

resource "aws_acm_certificate_validation" "alb" {
  count = local.issue_alb ? 1 : 0

  certificate_arn         = aws_acm_certificate.alb[0].arn
  validation_record_fqdns = [for domain in local.alb_domains : aws_route53_record.validation[domain].fqdn]
}

resource "aws_acm_certificate_validation" "cloudfront" {
  count    = local.issue_cloudfront ? 1 : 0
  provider = aws.us_east_1

  certificate_arn         = aws_acm_certificate.cloudfront[0].arn
  validation_record_fqdns = [for domain in local.cloudfront_domains : aws_route53_record.validation[domain].fqdn]
}

# リスナーと Distribution には必ず検証完了後の ARN か、利用者が確認した既存 ARN を渡す。
locals {
  alb_certificate_arn = local.certificates_enabled ? (
    local.issue_alb ? aws_acm_certificate_validation.alb[0].certificate_arn : var.existing_alb_certificate_arn
  ) : null
  cloudfront_certificate_arn = local.certificates_enabled ? (
    local.issue_cloudfront ? aws_acm_certificate_validation.cloudfront[0].certificate_arn : var.existing_cloudfront_certificate_arn
  ) : null
}
