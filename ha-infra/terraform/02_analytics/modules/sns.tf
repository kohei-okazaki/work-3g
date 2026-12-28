resource "aws_kms_key" "notifications" {
  description         = "Analysis notifications for ${local.resource_prefix}"
  enable_key_rotation = true
}

resource "aws_sns_topic" "healthinfo_analysis" {
  name              = local.resource_prefix
  kms_master_key_id = aws_kms_key.notifications.arn
}
