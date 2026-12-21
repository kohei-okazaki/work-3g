# DB クライアントは CloudShell 側で実行し、踏み台は SSM のポート転送に使う。
data "aws_ssm_parameter" "bastion_ami" {
  count = var.enable_bastion ? 1 : 0

  name            = "/aws/service/ami-amazon-linux-latest/al2023-ami-kernel-default-x86_64"
  with_decryption = false
}

resource "aws_instance" "bastion" {
  count = var.enable_bastion ? 1 : 0

  ami                         = data.aws_ssm_parameter.bastion_ami[0].value
  instance_type               = var.bastion_instance_type
  subnet_id                   = aws_subnet.public[0].id
  associate_public_ip_address = true
  vpc_security_group_ids      = [aws_security_group.bastion[0].id]
  iam_instance_profile        = aws_iam_instance_profile.bastion[0].name
  key_name                    = var.bastion_key_name != "" ? var.bastion_key_name : null

  root_block_device {
    encrypted             = true
    delete_on_termination = true
  }

  metadata_options {
    http_tokens = "required"
  }

  depends_on = [aws_iam_role_policy_attachment.bastion_ssm]
}
