locals {
  root_front_enabled = var.enable_root_front && local.certificates_enabled
  root_front_origin  = var.environment_domain == "" ? var.root_front_url : "https://${local.public_fqdns.root_front}"

  # Nuxt が生成する画面だけを URL 補完と OAC の読み取り対象にする。
  root_front_pages   = ["/account", "/apidata", "/healthinfo", "/inquiry", "/job", "/login", "/news", "/note", "/user/entry"]
  root_front_objects = concat(["/index.html", "/favicon.ico", "/_nuxt/*"], [for path in local.root_front_pages : "${path}/index.html"])

  # AWS 管理のキャッシュポリシー。HTML と更新されるマニフェストはキャッシュしない。
  root_front_cache = {
    mutable = "4135ea2d-6df8-44a3-9df3-4b5a84be39ad" # CachingDisabled
    assets  = "658327ea-f89d-4fab-a63d-7e88639e58f6" # CachingOptimized
  }
}

# 旧 Website、業務データ、Terraform State とは独立した配布先。
resource "aws_kms_key" "root_front" {
  count = local.root_front_enabled ? 1 : 0

  description         = "Management SPA objects for ${local.resource_prefix}"
  enable_key_rotation = true
}

# Distribution の ARN が確定してから、読み取りに必要な復号だけを許可する。
resource "aws_kms_key_policy" "root_front" {
  count  = local.root_front_enabled ? 1 : 0
  key_id = aws_kms_key.root_front[0].id

  policy = jsonencode({
    Version = "2012-10-17"
    Statement = [
      {
        Sid       = "EnableAccountIAMPermissions"
        Effect    = "Allow"
        Principal = { AWS = "arn:${data.aws_partition.current.partition}:iam::${data.aws_caller_identity.current.account_id}:root" }
        Action    = "kms:*"
        Resource  = "*"
      },
      {
        Sid       = "DecryptForRootFrontDistribution"
        Effect    = "Allow"
        Principal = { Service = "cloudfront.amazonaws.com" }
        Action    = "kms:Decrypt"
        Resource  = "*"
        Condition = { StringEquals = { "AWS:SourceArn" = aws_cloudfront_distribution.root_front[0].arn } }
      }
    ]
  })
}

resource "aws_s3_bucket" "root_front" {
  count = local.root_front_enabled ? 1 : 0

  bucket_prefix = "${local.resource_dns_label}-root-front-"
  force_destroy = false

  # 配布物や過去版が残っている場合、鍵だけ先に削除しない。
  depends_on = [aws_kms_key.root_front]
}

resource "aws_s3_bucket_ownership_controls" "root_front" {
  count  = local.root_front_enabled ? 1 : 0
  bucket = aws_s3_bucket.root_front[0].id

  rule {
    object_ownership = "BucketOwnerEnforced"
  }
}

resource "aws_s3_bucket_public_access_block" "root_front" {
  count  = local.root_front_enabled ? 1 : 0
  bucket = aws_s3_bucket.root_front[0].id

  block_public_acls       = true
  block_public_policy     = true
  ignore_public_acls      = true
  restrict_public_buckets = true
}

resource "aws_s3_bucket_versioning" "root_front" {
  count  = local.root_front_enabled ? 1 : 0
  bucket = aws_s3_bucket.root_front[0].id

  versioning_configuration {
    status = "Enabled"
  }
}

resource "aws_s3_bucket_server_side_encryption_configuration" "root_front" {
  count  = local.root_front_enabled ? 1 : 0
  bucket = aws_s3_bucket.root_front[0].id

  rule {
    apply_server_side_encryption_by_default {
      sse_algorithm     = "aws:kms"
      kms_master_key_id = aws_kms_key.root_front[0].arn
    }
  }
}

resource "aws_s3_bucket_policy" "root_front" {
  count  = local.root_front_enabled ? 1 : 0
  bucket = aws_s3_bucket.root_front[0].id

  # 同一アカウントの配布ロールには IAM 側で HTTPS の書き込みだけを付与する。
  policy = jsonencode({
    Version = "2012-10-17"
    Statement = [
      {
        Sid       = "ReadFromRootFrontDistribution"
        Effect    = "Allow"
        Principal = { Service = "cloudfront.amazonaws.com" }
        Action    = "s3:GetObject"
        Resource  = [for path in local.root_front_objects : "${aws_s3_bucket.root_front[0].arn}${path}"]
        Condition = { StringEquals = { "AWS:SourceArn" = aws_cloudfront_distribution.root_front[0].arn } }
      },
      {
        Sid       = "DenyInsecureTransport"
        Effect    = "Deny"
        Principal = "*"
        Action    = "s3:*"
        Resource  = [aws_s3_bucket.root_front[0].arn, "${aws_s3_bucket.root_front[0].arn}/*"]
        Condition = { Bool = { "aws:SecureTransport" = "false" } }
      }
    ]
  })

  depends_on = [aws_s3_bucket_public_access_block.root_front, aws_s3_bucket_ownership_controls.root_front]
}

resource "aws_cloudfront_origin_access_control" "root_front" {
  count = local.root_front_enabled ? 1 : 0

  name                              = "${local.resource_prefix}-root-front"
  origin_access_control_origin_type = "s3"
  signing_behavior                  = "always"
  signing_protocol                  = "sigv4"
}

resource "aws_cloudfront_function" "root_front" {
  count = local.root_front_enabled ? 1 : 0

  name    = "${local.resource_prefix}-root-front"
  runtime = "cloudfront-js-2.0"
  publish = true

  # オリジンのエラーを書き換えず、既知の画面だけをリクエスト時に解決する。
  code = <<-JS
    function handler(event) {
      var request = event.request;
      if (request.headers.host.value.toLowerCase() !== ${jsonencode(trimprefix(local.root_front_origin, "https://"))}) {
        return { statusCode: 403 };
      }

      var pages = ${jsonencode(local.root_front_pages)};
      var path = request.uri.replace(/\/$/, '');
      if (path === '' || /^\/user\/edit\/[0-9]+$/.test(path)) {
        request.uri = '/index.html';
      } else if (pages.indexOf(path) !== -1) {
        request.uri = path + '/index.html';
      }
      return request;
    }
  JS
}

resource "aws_cloudfront_response_headers_policy" "root_front" {
  for_each = local.root_front_enabled ? {
    mutable = "no-store"
    assets  = "public, max-age=31536000, immutable"
  } : {}

  name = "${local.resource_prefix}-root-front-${each.key}"

  custom_headers_config {
    items {
      header   = "Cache-Control"
      value    = each.value
      override = true
    }
  }

  security_headers_config {
    strict_transport_security {
      access_control_max_age_sec = 86400
      include_subdomains         = false
      preload                    = false
      override                   = true
    }
    content_type_options {
      override = true
    }
    frame_options {
      frame_option = "DENY"
      override     = true
    }
    referrer_policy {
      referrer_policy = "no-referrer"
      override        = true
    }
    content_security_policy {
      content_security_policy = "base-uri 'self'; object-src 'none'; frame-ancestors 'none'"
      override                = true
    }
  }
}

resource "aws_cloudfront_distribution" "root_front" {
  count = local.root_front_enabled ? 1 : 0

  enabled             = true
  is_ipv6_enabled     = true
  aliases             = [local.public_fqdns.root_front]
  default_root_object = "index.html"
  comment             = "${local.resource_prefix} management SPA"

  origin {
    origin_id                = "root-front-s3"
    domain_name              = aws_s3_bucket.root_front[0].bucket_regional_domain_name
    origin_access_control_id = aws_cloudfront_origin_access_control.root_front[0].id
  }

  default_cache_behavior {
    target_origin_id           = "root-front-s3"
    viewer_protocol_policy     = "redirect-to-https"
    allowed_methods            = ["GET", "HEAD"]
    cached_methods             = ["GET", "HEAD"]
    compress                   = true
    cache_policy_id            = local.root_front_cache.mutable
    response_headers_policy_id = aws_cloudfront_response_headers_policy.root_front["mutable"].id

    function_association {
      event_type   = "viewer-request"
      function_arn = aws_cloudfront_function.root_front[0].arn
    }
  }

  # 先に builds/latest.json を含む更新対象を判定し、残りのハッシュ付き資材だけを長期保持する。
  dynamic "ordered_cache_behavior" {
    for_each = [
      { path = "/_nuxt/builds/*", policy = "mutable" },
      { path = "/_nuxt/*", policy = "assets" }
    ]
    content {
      path_pattern               = ordered_cache_behavior.value.path
      target_origin_id           = "root-front-s3"
      viewer_protocol_policy     = "redirect-to-https"
      allowed_methods            = ["GET", "HEAD"]
      cached_methods             = ["GET", "HEAD"]
      compress                   = true
      cache_policy_id            = local.root_front_cache[ordered_cache_behavior.value.policy]
      response_headers_policy_id = aws_cloudfront_response_headers_policy.root_front[ordered_cache_behavior.value.policy].id

      function_association {
        event_type   = "viewer-request"
        function_arn = aws_cloudfront_function.root_front[0].arn
      }
    }
  }

  restrictions {
    geo_restriction {
      restriction_type = "none"
    }
  }

  viewer_certificate {
    acm_certificate_arn      = local.cloudfront_certificate_arn
    ssl_support_method       = "sni-only"
    minimum_protocol_version = "TLSv1.2_2021"
  }

  depends_on = [
    aws_s3_bucket_public_access_block.root_front,
    aws_s3_bucket_ownership_controls.root_front,
    aws_s3_bucket_versioning.root_front,
    aws_s3_bucket_server_side_encryption_configuration.root_front
  ]
}

resource "aws_route53_record" "root_front" {
  for_each = local.root_front_enabled && var.publish_root_front_dns ? toset(["A", "AAAA"]) : toset([])

  zone_id         = data.aws_route53_zone.public[0].zone_id
  name            = local.public_fqdns.root_front
  type            = each.key
  allow_overwrite = false

  alias {
    name                   = aws_cloudfront_distribution.root_front[0].domain_name
    zone_id                = aws_cloudfront_distribution.root_front[0].hosted_zone_id
    evaluate_target_health = false
  }

  depends_on = [aws_s3_bucket_policy.root_front, aws_kms_key_policy.root_front]
}
