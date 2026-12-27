resource "aws_s3_bucket" "app_data" {
  bucket        = "healthinfo-app-${var.app_env}"
  force_destroy = var.app_env == "dev" && var.allow_dev_bucket_cleanup

  # バケットが空でなく削除できない場合に、データの鍵だけ先に削除予約しない。
  depends_on = [aws_kms_key.app_data]
}

resource "aws_s3_bucket_ownership_controls" "app_data" {
  bucket = aws_s3_bucket.app_data.id

  rule {
    object_ownership = "BucketOwnerEnforced"
  }
}

resource "aws_s3_bucket_public_access_block" "app_data" {
  bucket = aws_s3_bucket.app_data.id

  block_public_acls       = true
  block_public_policy     = true
  ignore_public_acls      = true
  restrict_public_buckets = true
}

resource "aws_kms_key" "app_data" {
  description         = "Application data and Athena results for ${local.resource_prefix}"
  enable_key_rotation = true
}

resource "aws_s3_bucket_server_side_encryption_configuration" "app_data" {
  bucket = aws_s3_bucket.app_data.id

  rule {
    # IAM ではオブジェクト ARN を暗号化コンテキストに使用する。
    bucket_key_enabled = false

    apply_server_side_encryption_by_default {
      sse_algorithm     = "aws:kms"
      kms_master_key_id = aws_kms_key.app_data.arn
    }
  }
}

resource "aws_s3_bucket_notification" "eventbridge" {
  bucket      = aws_s3_bucket.app_data.id
  eventbridge = true
}

resource "aws_s3_bucket_versioning" "app_data" {
  count  = local.nutrition_count
  bucket = aws_s3_bucket.app_data.id

  versioning_configuration {
    status = "Enabled"
  }
}

resource "aws_s3_bucket_lifecycle_configuration" "athena_results" {
  bucket = aws_s3_bucket.app_data.id

  depends_on = [aws_s3_bucket_versioning.app_data]

  rule {
    id     = "expire-healthinfo-athena-results"
    status = "Enabled"

    filter {
      prefix = local.athena_result_prefix
    }

    expiration {
      days = var.athena_result_expiration_days
    }

    # 版管理後も期限切れの Athena 結果を非現行版として残し続けない。
    dynamic "noncurrent_version_expiration" {
      for_each = var.nutrition_import[*]
      content {
        noncurrent_days = 1
      }
    }
  }

  # 現行の原本は保持する。日次の analysis/ や既存の業務ファイルは対象に含めない。
  dynamic "rule" {
    for_each = var.nutrition_import == null ? {} : { import = 365, results = 90 }
    content {
      id     = "nutrition-${rule.key}"
      status = "Enabled"
      filter {
        prefix = "foods/${rule.key}/"
      }
      dynamic "expiration" {
        for_each = rule.key == "results" ? [90] : []
        content {
          days = expiration.value
        }
      }
      noncurrent_version_expiration {
        noncurrent_days = rule.value
      }
      abort_incomplete_multipart_upload {
        days_after_initiation = 1
      }
    }
  }

  rule {
    id     = "abort-incomplete-multipart-uploads"
    status = "Enabled"

    filter {
      prefix = local.athena_result_prefix
    }

    abort_incomplete_multipart_upload {
      days_after_initiation = 1
    }
  }
}
