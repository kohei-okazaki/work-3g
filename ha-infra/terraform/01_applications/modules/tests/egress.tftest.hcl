mock_provider "aws" {
  alias = "us_east_1"
}

mock_provider "aws" {
  override_during = plan

  mock_data "aws_region" {
    defaults = { region = "ap-northeast-1" }
  }
}

# 送信先のSGをplan時点で区別できるようにする。
override_resource {
  target          = aws_security_group.db
  override_during = plan
  values          = { id = "sg-00000001" }
}

override_resource {
  target          = aws_security_group.api_task
  override_during = plan
  values          = { id = "sg-00000002" }
}

override_resource {
  target          = aws_security_group.root_api_task
  override_during = plan
  values          = { id = "sg-00000003" }
}

override_resource {
  target          = aws_security_group.track_task
  override_during = plan
  values          = { id = "sg-00000004" }
}

variables {
  enable_bastion = true
  https_egress_cidrs = {
    ecs     = ["192.0.2.0/28"]
    java    = ["198.51.100.10/32"]
    bastion = ["203.0.113.0/28"]
  }
}

run "no_unrestricted_egress" {
  command = plan
  plan_options {
    target = [
      aws_security_group.shared_db_client, aws_security_group.internal_app_client,
      aws_security_group.bastion, aws_security_group.dashboard_ingress,
      aws_security_group.api_task, aws_security_group.root_api_task,
      aws_security_group.track_task, aws_security_group.db
    ]
  }

  assert {
    condition = alltrue([
      for rule in concat(
        tolist(aws_security_group.shared_db_client.egress),
        tolist(aws_security_group.internal_app_client.egress),
        tolist(aws_security_group.bastion[0].egress),
        tolist(aws_security_group.track_task.egress)
      ) : rule.protocol == "tcp" && rule.from_port == rule.to_port &&
      contains([80, 443, 3306], rule.to_port) &&
      !contains(coalesce(rule.cidr_blocks, []), "0.0.0.0/0") &&
      length(coalesce(rule.ipv6_cidr_blocks, [])) == 0 &&
      (rule.to_port == 443 || length(coalesce(rule.cidr_blocks, [])) == 0)
    ])
    error_message = "送信は必要なTCPポートと宛先に限定してください。"
  }

  assert {
    condition = alltrue([
      for sg in [
        aws_security_group.dashboard_ingress, aws_security_group.api_task,
        aws_security_group.root_api_task, aws_security_group.db
      ] : length(sg.egress) == 0
    ])
    error_message = "受信用のセキュリティグループから送信を許可しないでください。"
  }

  assert {
    condition = alltrue([
      for sg in [aws_security_group.shared_db_client, aws_security_group.bastion[0]] :
      one([for rule in sg.egress : one(rule.security_groups) if rule.to_port == 3306]) == aws_security_group.db.id
    ])
    error_message = "DBクライアントと踏み台からRDSへMySQLで接続できる必要があります。"
  }

  assert {
    condition = toset([
      for rule in aws_security_group.internal_app_client.egress : one(rule.security_groups) if rule.to_port == 80
      ]) == toset([
      aws_security_group.api_task.id, aws_security_group.root_api_task.id, aws_security_group.track_task.id
    ])
    error_message = "内部HTTPの宛先はAPI、管理API、Trackに限定してください。"
  }

  assert {
    condition = (
      one(aws_security_group.track_task.egress).to_port == 443 &&
      toset(one(aws_security_group.track_task.egress).cidr_blocks) == var.https_egress_cidrs.ecs &&
      toset(one(aws_security_group.track_task.egress).prefix_list_ids) == toset([
        data.aws_prefix_list.s3.id, data.aws_prefix_list.dynamodb.id
      ])
    )
    error_message = "Trackの送信先はECS共通のHTTPS宛先とS3、DynamoDBに限定してください。"
  }

  assert {
    condition = one([
      for rule in aws_security_group.internal_app_client.egress :
      toset(rule.cidr_blocks) == setunion(var.https_egress_cidrs.ecs, var.https_egress_cidrs.java) &&
      one(rule.prefix_list_ids) == data.aws_prefix_list.s3.id if rule.to_port == 443
    ])
    error_message = "JavaタスクのHTTPS送信先はECS共通、Java追加分とS3に限定してください。"
  }

  assert {
    condition = (
      one([for rule in aws_security_group.bastion[0].egress : one(rule.prefix_list_ids) if rule.to_port == 80]) == data.aws_prefix_list.s3.id &&
      one([
        for rule in aws_security_group.bastion[0].egress :
        toset(rule.cidr_blocks) == var.https_egress_cidrs.bastion &&
        one(rule.prefix_list_ids) == data.aws_prefix_list.s3.id if rule.to_port == 443
      ])
    )
    error_message = "踏み台からのHTTPはS3、HTTPSは踏み台用の宛先とS3に限定してください。"
  }
}

run "reject_internet" {
  command = plan
  plan_options {
    target = [aws_security_group.track_task]
  }
  variables {
    https_egress_cidrs = {
      ecs     = ["0.0.0.0/0"]
      java    = []
      bastion = ["203.0.113.0/28"]
    }
  }
  expect_failures = [var.https_egress_cidrs]
}

run "reject_invalid_address" {
  command = plan
  plan_options {
    target = [aws_security_group.bastion]
  }
  variables {
    https_egress_cidrs = {
      ecs     = ["192.0.2.0/28"]
      java    = []
      bastion = ["invalid"]
    }
  }
  expect_failures = [var.https_egress_cidrs]
}

run "reject_empty_ecs" {
  command = plan
  plan_options {
    target = [aws_security_group.track_task]
  }
  variables {
    https_egress_cidrs = {
      ecs     = []
      java    = []
      bastion = ["203.0.113.0/28"]
    }
  }
  expect_failures = [var.https_egress_cidrs]
}

run "reject_broad_java_ranges" {
  command = plan
  plan_options {
    target = [aws_security_group.internal_app_client]
  }
  variables {
    https_egress_cidrs = {
      ecs     = ["192.0.2.0/28"]
      java    = ["0.0.0.0/1", "128.0.0.0/1"]
      bastion = ["203.0.113.0/28"]
    }
  }
  expect_failures = [var.https_egress_cidrs]
}
