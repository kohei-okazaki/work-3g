# 同一のモック環境で新規作成、公開範囲の変更、停止、再開を検証する。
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

mock_provider "aws" {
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
  mock_resource "aws_lb" {
    defaults = {
      arn      = "arn:aws:elasticloadbalancing:ap-northeast-1:123456789012:loadbalancer/app/example/1234567890abcdef"
      dns_name = "public.example.com"
      zone_id  = "ZALBEXAMPLE"
    }
  }
  mock_resource "aws_lb_listener" {
    defaults = { arn = "arn:aws:elasticloadbalancing:ap-northeast-1:123456789012:listener/app/example/1234567890abcdef/1234567890abcdef" }
  }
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
  mock_resource "aws_ecs_cluster" {
    defaults = { arn = "arn:aws:ecs:ap-northeast-1:123456789012:cluster/test" }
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

# 登録先の取り違えも検出できるよう、Cloud Map の ARN をサービス別にする。
override_resource {
  target = aws_service_discovery_service.api
  values = { arn = "arn:aws:servicediscovery:ap-northeast-1:123456789012:service/srv-api" }
}
override_resource {
  target = aws_service_discovery_service.root_api
  values = { arn = "arn:aws:servicediscovery:ap-northeast-1:123456789012:service/srv-root" }
}
override_resource {
  target = aws_service_discovery_service.track
  values = { arn = "arn:aws:servicediscovery:ap-northeast-1:123456789012:service/srv-track" }
}

override_resource {
  target = aws_lb_target_group.public["dashboard"]
  values = { arn = "arn:aws:elasticloadbalancing:ap-northeast-1:123456789012:targetgroup/dashboard/1234567890abcdef" }
}

override_resource {
  target = aws_lb_target_group.public["api"]
  values = { arn = "arn:aws:elasticloadbalancing:ap-northeast-1:123456789012:targetgroup/api/1234567890abcdef" }
}

override_resource {
  target = aws_lb_target_group.public["root_api"]
  values = { arn = "arn:aws:elasticloadbalancing:ap-northeast-1:123456789012:targetgroup/root-api/1234567890abcdef" }
}

variables {
  https_egress_cidrs         = { ecs = ["192.0.2.0/28"], java = [], bastion = [] }
  public_zone_id             = "ZEXAMPLE"
  environment_domain         = "dev.example.com"
  enable_public_certificates = true
  enable_public_alb          = true
  alb_ingress_cidrs          = ["192.0.2.0/24"]
}

run "bootstrap_dashboard_only" {
  command = apply
  variables {
    bootstrap_ecs_services = true
    api_allowed_cidrs      = ["192.0.2.1/32"]
  }

  assert {
    condition = (
      length(aws_lb.public) == 1 && !aws_lb.public[0].internal &&
      aws_lb.public[0].load_balancer_type == "application" &&
      length(aws_lb.public[0].subnets) == 2 &&
      one(aws_lb.public[0].security_groups) == aws_security_group.public_alb[0].id &&
      keys(output.target_group_arns) == ["dashboard"] &&
      length(aws_ecs_service.dashboard.load_balancer) == 1 &&
      length(aws_ecs_service.root_api.load_balancer) == 0 &&
      length(aws_ecs_service.api.load_balancer) == 0 &&
      length(aws_security_group_rule.from_public_alb) == 1 &&
      length(aws_lb_listener_rule.https) == 1 && length(aws_lb_listener_rule.http) == 1 &&
      length(aws_route53_record.alb) == 0 && length(output.public_endpoints) == 0 &&
      length(data.aws_ecs_service.deployed) == 0 && aws_ecs_service.dashboard.desired_count == 0
    )
    error_message = "初回は希望数 0、管理 CIDR 空、一般 API 非公開、Alias なしで Dashboard だけを関連付けます。"
  }

  assert {
    condition = (
      length(aws_lb_listener.public) == 2 &&
      aws_lb_listener.public["https"].certificate_arn == output.alb_certificate_arn &&
      aws_lb_listener.public["https"].ssl_policy == "ELBSecurityPolicy-TLS13-1-2-2021-06" &&
      aws_lb_listener.public["https"].port == 443 && aws_lb_listener.public["http"].port == 80 &&
      alltrue([for listener in aws_lb_listener.public :
        listener.default_action[0].type == "fixed-response" &&
        listener.default_action[0].fixed_response[0].status_code == "404"
      ]) && length(aws_lb_listener_rule.deny_health) == 2 &&
      alltrue([for rule in aws_lb_listener_rule.deny_health :
        rule.priority == 1 && rule.action[0].fixed_response[0].status_code == "404" &&
        one(rule.condition).path_pattern[0].values == toset(["/healthz*", "/actuator*"])
      ])
    )
    error_message = "東京の検証済み証明書と TLS 1.2 以上を使用し、両ポートで未知 Host と監視パスを拒否してください。"
  }
}

run "publish_all" {
  command = apply
  variables {
    publish_alb_dns         = true
    root_api_allowed_cidrs  = ["192.0.2.4/32"]
    enable_public_api       = true
    api_allowed_cidrs       = ["192.0.2.8/32", "192.0.2.9/32", "192.0.2.10/32", "192.0.2.11/32"]
    dashboard_desired_count = 1
    api_desired_count       = 1
    root_api_desired_count  = 1
    track_desired_count     = 1
  }

  assert {
    condition = (
      output.public_alb_enabled && output.alb_dns_name == "public.example.com" &&
      output.public_endpoints == {
        dashboard = "https://dashboard.dev.example.com/"
        root_api  = "https://root-api.dev.example.com/api/root/"
        api       = "https://api.dev.example.com/api/"
      } &&
      alltrue([for name, record in aws_route53_record.alb :
        record.name == output.public_fqdns[name] && record.type == "A" &&
        one(record.alias).name == output.alb_dns_name && one(record.alias).zone_id == aws_lb.public[0].zone_id
      ]) && length(aws_lb.public) == 1 && length(aws_lb_target_group.public) == 3 &&
      length(aws_ecs_service.track.load_balancer) == 0
    )
    error_message = "公開対象は共有 ALB の 3 ホストだけです。Track と Batch は登録しません。"
  }

  assert {
    condition = (
      aws_lb.public[0].xff_header_processing_mode == "append" && !aws_lb.public[0].enable_xff_client_port &&
      one([for env in local.dashboard_environment : env.value if env.name == "APP_ALB_HOST"]) == "dashboard.dev.example.com" &&
      one([for env in local.api_environment : env.value if env.name == "APP_ALB_HOST"]) == "api.dev.example.com" &&
      one([for env in local.api_environment : env.value if env.name == "APP_ALB_PORT"]) == "8081" &&
      one([for env in local.root_api_environment : env.value if env.name == "APP_ALB_HOST"]) == "root-api.dev.example.com" &&
      one([for env in local.root_api_environment : env.value if env.name == "APP_ALB_PORT"]) == "8082" &&
      one([for env in local.root_api_environment : env.value if env.name == "SERVER_PORT"]) == "80" &&
      one([for env in local.root_api_environment : env.value if env.name == "FRONT_URL"]) == "https://root.dev.example.com" &&
      alltrue([for environment in [local.api_environment, local.dashboard_environment, local.root_api_environment] :
        one([for env in environment : env.value if env.name == "APP_ALB_SUBNETS"]) == join(",", slice(var.public_subnet_cidrs, 0, var.az_count))
      ]) &&
      toset([for port in jsondecode(aws_ecs_task_definition.api.container_definitions)[0].portMappings : port.containerPort]) == toset([80, 8081]) &&
      toset([for port in jsondecode(aws_ecs_task_definition.root_api.container_definitions)[0].portMappings : port.containerPort]) == toset([80, 8082]) &&
      one([for env in local.dashboard_environment : env.value if env.name == "HEALTHINFO_DASHBOARD_URL"]) == "https://dashboard.dev.example.com/" &&
      startswith(local.api_internal_base_url, "http://ha-api.")
    )
    error_message = "公開 HTTPS の信頼範囲と Cloud Map 用の内部 HTTP を分離してください。"
  }

  assert {
    condition = alltrue([for key, item in {
      dashboard = { service = aws_ecs_service.dashboard, container = "DashboardContainer", path = "/healthz", grace = 300 }
      root_api  = { service = aws_ecs_service.root_api, container = "RootApiContainer", path = "/actuator/health/liveness", grace = 120 }
      api       = { service = aws_ecs_service.api, container = "ApiContainer", path = "/actuator/health/liveness", grace = 120 }
      } : item.service.health_check_grace_period_seconds == item.grace &&
      one(item.service.load_balancer).container_name == item.container &&
      one(item.service.load_balancer).container_port == { dashboard = 80, api = 8081, root_api = 8082 }[key] &&
      aws_lb_target_group.public[key].port == one(item.service.load_balancer).container_port &&
      one(item.service.load_balancer).target_group_arn == output.target_group_arns[key] &&
      aws_lb_target_group.public[key].target_type == "ip" &&
      aws_lb_target_group.public[key].protocol == "HTTP" &&
      aws_lb_target_group.public[key].health_check[0].path == item.path &&
      aws_lb_target_group.public[key].health_check[0].matcher == "200"
    ])
    error_message = "各コンテナを IP 型 TG に関連付け、専用の監視先で 200 だけを受け入れてください。"
  }

  assert {
    condition = (
      length(aws_lb_listener_rule.http) == 4 && length(aws_lb_listener_rule.https) == 4 &&
      alltrue([for key, route in local.alb_routes :
        aws_lb_listener_rule.https[key].action[0].target_group_arn == output.target_group_arns[route.service] &&
        aws_lb_listener_rule.http[key].action[0].redirect[0].host == route.host &&
        aws_lb_listener_rule.http[key].action[0].redirect[0].protocol == "HTTPS" &&
        aws_lb_listener_rule.http[key].action[0].redirect[0].port == "443" &&
        alltrue([for rule in [aws_lb_listener_rule.http[key], aws_lb_listener_rule.https[key]] :
          one([for c in rule.condition : one(c.host_header[0].values) if length(c.host_header) > 0]) == output.public_fqdns[route.service] &&
          one([for c in rule.condition : c.source_ip[0].values if length(c.source_ip) > 0]) == toset(route.cidrs) &&
          length(route.cidrs) <= 3
        ])
      ]) &&
      toset(local.alb_routes["root_api-0"].cidrs) == var.root_api_allowed_cidrs &&
      toset(local.alb_routes["dashboard-0"].cidrs) == var.alb_ingress_cidrs &&
      toset(concat(local.alb_routes["api-0"].cidrs, local.alb_routes["api-1"].cidrs)) == var.api_allowed_cidrs
    )
    error_message = "HTTP と HTTPS はホスト・送信元を同じ範囲に限定し、4 件以上の CIDR は分割してください。"
  }

  assert {
    condition = (
      length(aws_security_group.public_alb[0].ingress) == 2 &&
      alltrue([for r in aws_security_group.public_alb[0].ingress :
        r.protocol == "tcp" && r.from_port == r.to_port && contains([80, 443], r.to_port) &&
        toset(r.cidr_blocks) == var.alb_ingress_cidrs
      ]) && length(aws_security_group_rule.from_public_alb) == 3 &&
      alltrue([for name, r in aws_security_group_rule.from_public_alb :
        r.source_security_group_id == aws_security_group.public_alb[0].id &&
        r.security_group_id == local.alb_services[name].security_group_id &&
        r.protocol == "tcp" && r.from_port == { dashboard = 80, api = 8081, root_api = 8082 }[name] && r.to_port == r.from_port && length(coalesce(r.cidr_blocks, [])) == 0
        ]) && toset([for r in aws_security_group.public_alb[0].egress :
        one(r.security_groups) if r.from_port == {
          (aws_security_group.dashboard_ingress.id) = 80
          (aws_security_group.api_task.id)          = 8081
          (aws_security_group.root_api_task.id)     = 8082
        }[one(r.security_groups)] && r.to_port == r.from_port && r.protocol == "tcp" && length(coalesce(r.cidr_blocks, [])) == 0
      ]) == toset([aws_security_group.dashboard_ingress.id, aws_security_group.api_task.id, aws_security_group.root_api_task.id])
    )
    error_message = "ALB だけが許可元から受信し、対象タスク SG の HTTP にのみ送信してください。"
  }

  assert {
    condition = (
      alltrue([for sg in [
        aws_security_group.dashboard_ingress, aws_security_group.api_task, aws_security_group.root_api_task,
        aws_security_group.track_task, aws_security_group.shared_db_client, aws_security_group.internal_app_client, aws_security_group.batch_client
        ] : alltrue([for r in coalesce(sg.ingress, []) :
          length(coalesce(r.cidr_blocks, [])) == 0 && length(coalesce(r.ipv6_cidr_blocks, [])) == 0
      ])]) &&
      alltrue([for rule in [
        aws_security_group_rule.api_from_dashboard, aws_security_group_rule.api_from_batch,
        aws_security_group_rule.root_api_from_internal_app, aws_security_group_rule.track_from_internal_app
        ] : rule.protocol == "tcp" && rule.from_port == 80 && rule.to_port == 80 &&
        length(coalesce(rule.cidr_blocks, [])) == 0 && length(coalesce(rule.ipv6_cidr_blocks, [])) == 0
      ]) &&
      aws_security_group_rule.api_from_dashboard.source_security_group_id == aws_security_group.dashboard_ingress.id &&
      aws_security_group_rule.api_from_batch.source_security_group_id == aws_security_group.batch_client.id &&
      aws_security_group_rule.root_api_from_internal_app.source_security_group_id == aws_security_group.batch_client.id &&
      aws_security_group_rule.track_from_internal_app.source_security_group_id == aws_security_group.batch_client.id &&
      strcontains(output.batch_run_command, aws_security_group.batch_client.id) &&
      alltrue([for service in [aws_ecs_service.dashboard, aws_ecs_service.api, aws_ecs_service.root_api, aws_ecs_service.track] :
        !contains(service.network_configuration[0].security_groups, aws_security_group.batch_client.id) &&
        !contains(service.network_configuration[0].security_groups, aws_security_group.public_alb[0].id)
      ])
    )
    error_message = "タスクへの直接受信を拒否し、内部からは Dashboard → API と Batch → 各 API だけを許可してください。"
  }
}

run "stop_alb" {
  assert {
    condition     = one([for env in local.dashboard_environment : env.value if env.name == "HEALTHINFO_DASHBOARD_URL"]) == "https://dashboard.dev.example.com/"
    error_message = "ALB の停止中もメールの起点を変更しないでください。"
  }

  command = apply
  variables {
    enable_public_alb       = false
    publish_alb_dns         = true
    root_api_allowed_cidrs  = ["192.0.2.4/32"]
    enable_public_api       = true
    api_allowed_cidrs       = ["192.0.2.8/32"]
    dashboard_desired_count = 1
    api_desired_count       = 1
    root_api_desired_count  = 1
    track_desired_count     = 1
  }

  assert {
    condition = (
      alltrue([for sg in [
        aws_security_group.dashboard_ingress, aws_security_group.api_task, aws_security_group.root_api_task,
        aws_security_group.track_task, aws_security_group.shared_db_client, aws_security_group.internal_app_client, aws_security_group.batch_client
        ] : alltrue([for r in coalesce(sg.ingress, []) :
          length(coalesce(r.cidr_blocks, [])) == 0 && length(coalesce(r.ipv6_cidr_blocks, [])) == 0
      ])]) &&
      !output.public_alb_enabled && output.alb_dns_name == null &&
      output.root_front_url == "https://root.dev.example.com" &&
      one([for env in local.root_api_environment : env.value if env.name == "FRONT_URL"]) == output.root_front_url &&
      length(output.target_group_arns) == 0 && length(output.public_endpoints) == 0 &&
      length(aws_lb.public) + length(aws_lb_listener.public) + length(aws_lb_target_group.public) +
      length(aws_lb_listener_rule.http) + length(aws_lb_listener_rule.https) + length(aws_lb_listener_rule.deny_health) +
      length(aws_security_group.public_alb) + length(aws_security_group_rule.from_public_alb) + length(aws_route53_record.alb) == 0 &&
      alltrue([for service in [aws_ecs_service.dashboard, aws_ecs_service.api, aws_ecs_service.root_api, aws_ecs_service.track] :
        service.desired_count == 1 && service.network_configuration[0].assign_public_ip && length(service.load_balancer) == 0
      ])
    )
    error_message = "停止時は ALB 専用資源と関連付けだけを解除し、希望数と外向き IP を維持してください。"
  }

  assert {
    condition = (
      aws_service_discovery_private_dns_namespace.app.vpc == aws_vpc.main.id &&
      aws_service_discovery_private_dns_namespace.app.name == "healthinfo-app-dev.local" &&
      alltrue([for name, route in {
        ha-api   = { dns = aws_service_discovery_service.api, service = aws_ecs_service.api }
        ha-root  = { dns = aws_service_discovery_service.root_api, service = aws_ecs_service.root_api }
        ha-track = { dns = aws_service_discovery_service.track, service = aws_ecs_service.track }
        } : route.dns.name == name && route.dns.dns_config[0].namespace_id == aws_service_discovery_private_dns_namespace.app.id &&
        one(route.dns.dns_config[0].dns_records).type == "A" &&
        one(route.service.service_registries).registry_arn == route.dns.arn
      ])
    )
    error_message = "ALB 停止中も一般 API・管理 API・Track を VPC 内の対応する Cloud Map 名に登録してください。"
  }

  assert {
    condition = (
      alltrue([for task in [aws_ecs_task_definition.dashboard, aws_ecs_task_definition.batch] :
        one([for e in one(jsondecode(task.container_definitions)).environment : e.value if e.name == "HEALTHINFO_API_URL"]) == "http://ha-api.healthinfo-app-dev.local/api/"
      ]) &&
      one([for e in one(jsondecode(aws_ecs_task_definition.batch.container_definitions)).environment : e.value if e.name == "ROOT_API_URL"]) == "http://ha-root.healthinfo-app-dev.local/api/root/" &&
      one([for e in one(jsondecode(aws_ecs_task_definition.batch.container_definitions)).environment : e.value if e.name == "HEALTHINFO_TRACK_API_URL"]) == "http://ha-track.healthinfo-app-dev.local/api/" &&
      one([for e in one(jsondecode(aws_ecs_task_definition.track.container_definitions)).environment : e.value if e.name == "DJANGO_ALLOWED_HOSTS"]) == "ha-track.healthinfo-app-dev.local" &&
      contains(one(jsondecode(aws_ecs_task_definition.track.container_definitions)).command, "0.0.0.0:80") &&
      alltrue([for task in [aws_ecs_task_definition.batch, aws_ecs_task_definition.track] :
        one([for s in one(jsondecode(task.container_definitions)).secrets : s.valueFrom if s.name == "TRACK_SIGNING_KEY"]) == local.track_signing_key_parameter_arn
      ])
    )
    error_message = "内部 HTTP の接続先、Track の待受・許可ホスト、Batch と Track の署名鍵参照を維持してください。"
  }

  assert {
    condition = (
      alltrue([for service in [aws_ecs_service.dashboard, aws_ecs_service.api, aws_ecs_service.root_api] :
        contains(service.network_configuration[0].security_groups, aws_security_group.shared_db_client.id) &&
        contains(service.network_configuration[0].security_groups, aws_security_group.internal_app_client.id)
      ]) &&
      contains(aws_ecs_service.dashboard.network_configuration[0].security_groups, aws_security_group.dashboard_ingress.id) &&
      contains(aws_ecs_service.api.network_configuration[0].security_groups, aws_security_group.api_task.id) &&
      contains(aws_ecs_service.root_api.network_configuration[0].security_groups, aws_security_group.root_api_task.id) &&
      aws_ecs_service.track.network_configuration[0].security_groups == toset([aws_security_group.track_task.id]) &&
      strcontains(output.batch_run_command, "securityGroups=[${aws_security_group.shared_db_client.id},${aws_security_group.internal_app_client.id},${aws_security_group.batch_client.id}]")
    )
    error_message = "Batch は専用 SG と HTTP・DB 送信用 SG で起動し、Track に DB 接続権を付与しないでください。"
  }

  assert {
    condition = alltrue([for route in [
      { rule = aws_security_group_rule.api_from_dashboard, from = aws_security_group.dashboard_ingress.id, to = aws_security_group.api_task.id },
      { rule = aws_security_group_rule.api_from_batch, from = aws_security_group.batch_client.id, to = aws_security_group.api_task.id },
      { rule = aws_security_group_rule.root_api_from_internal_app, from = aws_security_group.batch_client.id, to = aws_security_group.root_api_task.id },
      { rule = aws_security_group_rule.track_from_internal_app, from = aws_security_group.batch_client.id, to = aws_security_group.track_task.id }
      ] : route.rule.type == "ingress" && route.rule.protocol == "tcp" && route.rule.from_port == 80 && route.rule.to_port == 80 &&
      route.rule.source_security_group_id == route.from && route.rule.security_group_id == route.to
    ])
    error_message = "ALB 停止時も内部 HTTP の送信元 SG と受信先 SG の組み合わせを維持してください。"
  }

  assert {
    condition = (
      length(aws_route53_record.validation) == 4 && output.alb_certificate_arn == run.publish_all.alb_certificate_arn &&
      output.cloudfront_certificate_arn == run.publish_all.cloudfront_certificate_arn &&
      output.app_data_bucket_name == run.publish_all.app_data_bucket_name &&
      local.dashboard_image_uri == "registry.example/test:dev-dashboard" && local.api_image_uri == "registry.example/test:dev-api" &&
      local.root_api_image_uri == "registry.example/test:dev-root-api" && local.track_image_uri == "registry.example/test:dev-track" &&
      alltrue([for service in [aws_ecs_service.api, aws_ecs_service.root_api, aws_ecs_service.track] : length(service.service_registries) == 1])
    )
    error_message = "停止中も証明書・検証 CNAME・共用 S3・配布済みイメージ・Cloud Map を維持してください。"
  }
}

run "restart_with_admin_only" {
  command = apply
  variables {
    root_api_allowed_cidrs  = ["192.0.2.4/32"]
    publish_alb_dns         = true
    dashboard_desired_count = 1
    root_api_desired_count  = 1
  }

  assert {
    condition = (
      length(aws_lb.public) == 1 && keys(output.public_endpoints) == ["dashboard", "root_api"] &&
      length(aws_ecs_service.api.load_balancer) == 0 && length(aws_ecs_service.root_api.load_balancer) == 1 &&
      length(aws_route53_record.validation) == 4 && output.alb_certificate_arn == run.stop_alb.alb_certificate_arn &&
      local.dashboard_image_uri == "registry.example/test:dev-dashboard" && aws_ecs_service.dashboard.desired_count == 1
    )
    error_message = "再開時に対象ホストだけを復元してください。"
  }
}

run "serve_root_front_with_alb" {
  command = apply
  variables {
    enable_root_front       = true
    publish_root_front_dns  = true
    publish_alb_dns         = true
    root_api_allowed_cidrs  = ["192.0.2.4/32"]
    dashboard_desired_count = 1
    root_api_desired_count  = 1
  }

  assert {
    condition = (
      keys(output.public_endpoints) == ["dashboard", "root_api", "root_front"] &&
      output.root_front_url == "https://root.dev.example.com" &&
      output.root_front_bucket_name != output.app_data_bucket_name &&
      output.public_endpoints.root_api == "https://root-api.dev.example.com/api/root/" &&
      one([for env in local.root_api_environment : env.value if env.name == "FRONT_URL"]) == output.root_front_url &&
      aws_cloudfront_distribution.root_front[0].viewer_certificate[0].acm_certificate_arn == output.cloudfront_certificate_arn
    )
    error_message = "管理 API の許可オリジンと米国東部の検証済み証明書を新しい管理画面に合わせてください。"
  }
}

# 以下の plan は alb_switch.mjs で比較する。同じ入力でも生じるモックの差分を先に採取する。
run "plan_keep_alb" {
  command = plan
  variables {
    enable_root_front       = true
    publish_root_front_dns  = true
    publish_alb_dns         = true
    root_api_allowed_cidrs  = ["192.0.2.4/32"]
    dashboard_desired_count = 1
    root_api_desired_count  = 1
  }
}

run "plan_stop_alb" {
  command = plan
  variables {
    enable_public_alb       = false
    enable_root_front       = true
    publish_root_front_dns  = true
    publish_alb_dns         = true
    root_api_allowed_cidrs  = ["192.0.2.4/32"]
    dashboard_desired_count = 1
    root_api_desired_count  = 1
  }
}

run "keep_root_front_without_alb" {
  command = apply
  variables {
    enable_public_alb       = false
    enable_root_front       = true
    publish_root_front_dns  = true
    publish_alb_dns         = true
    root_api_allowed_cidrs  = ["192.0.2.4/32"]
    dashboard_desired_count = 1
    root_api_desired_count  = 1
  }

  assert {
    condition = (
      length(aws_lb.public) == 0 && length(aws_route53_record.alb) == 0 &&
      output.public_endpoints == { root_front = "https://root.dev.example.com" } &&
      output.root_front_bucket_name == run.serve_root_front_with_alb.root_front_bucket_name &&
      output.root_front_distribution_id == run.serve_root_front_with_alb.root_front_distribution_id &&
      output.root_front_kms_key_arn == run.serve_root_front_with_alb.root_front_kms_key_arn &&
      length(aws_route53_record.root_front) == 2
    )
    error_message = "ALB 停止後も管理画面の配信先・鍵・Alias を維持してください。"
  }
}

run "plan_restart_alb" {
  command = plan
  variables {
    enable_root_front       = true
    publish_root_front_dns  = true
    publish_alb_dns         = true
    root_api_allowed_cidrs  = ["192.0.2.4/32"]
    dashboard_desired_count = 1
    root_api_desired_count  = 1
  }

  assert {
    condition = (
      keys(output.public_endpoints) == ["dashboard", "root_api", "root_front"] &&
      aws_ecs_service.dashboard.desired_count == 1 && aws_ecs_service.root_api.desired_count == 1 &&
      length(aws_ecs_service.api.load_balancer) == 0 && length(aws_ecs_service.track.load_balancer) == 0 &&
      output.root_front_distribution_id == run.serve_root_front_with_alb.root_front_distribution_id &&
      output.root_front_bucket_name == run.serve_root_front_with_alb.root_front_bucket_name
    )
    error_message = "再開時は公開を許可したサービスだけを関連付け、稼働数と管理画面の配信先を維持してください。"
  }
}

run "reject_mismatched_front_before_distribution" {
  command = plan
  variables {
    root_front_url = "https://other.example.com"
  }
  expect_failures = [var.root_front_url]
}

run "reject_front_path" {
  command = plan
  variables {
    root_front_url = "https://root.dev.example.com/"
  }
  expect_failures = [var.root_front_url]
}

run "reject_insecure_dashboard_url" {
  command = plan
  variables {
    health_info_dashboard_url = "http://dashboard.dev.example.com/"
  }
  expect_failures = [var.health_info_dashboard_url]
}

run "reject_other_dashboard_host" {
  command = plan
  variables {
    health_info_dashboard_url = "https://other.example.com/"
  }
  expect_failures = [var.health_info_dashboard_url]
}

run "reject_missing_certificate" {
  command = plan
  variables {
    enable_public_certificates = false
  }
  expect_failures = [var.enable_public_alb]
}

run "reject_single_az" {
  command = plan
  variables {
    az_count = 1
  }
  expect_failures = [var.enable_public_alb]
}

run "reject_empty_ingress" {
  command = plan
  variables {
    alb_ingress_cidrs = []
  }
  expect_failures = [var.enable_public_alb]
}

run "reject_missing_api_cidr" {
  command = plan
  variables {
    enable_public_api = true
  }
  expect_failures = [var.enable_public_api]
}

run "reject_all_admin" {
  command = plan
  variables {
    alb_ingress_cidrs      = ["0.0.0.0/0"]
    root_api_allowed_cidrs = ["0.0.0.0/0"]
  }
  expect_failures = [var.enable_public_alb]
}

run "reject_split_internet" {
  command = plan
  variables {
    alb_ingress_cidrs = ["0.0.0.0/0"]
    enable_public_api = true
    api_allowed_cidrs = ["0.0.0.0/1", "128.0.0.0/2", "192.0.0.0/2"]
  }
  expect_failures = [var.enable_public_alb]
}

run "reject_outside_range" {
  command = plan
  variables {
    api_allowed_cidrs = ["198.51.100.10/32"]
  }
  expect_failures = [var.enable_public_alb]
}

run "reject_ipv6" {
  command = plan
  variables {
    alb_ingress_cidrs = ["::/0"]
  }
  expect_failures = [var.alb_ingress_cidrs]
}

run "reject_host_bits" {
  command = plan
  variables {
    alb_ingress_cidrs = ["192.0.2.1/24"]
  }
  expect_failures = [var.alb_ingress_cidrs]
}

run "reject_legacy_api" {
  command = plan
  variables {
    api_public_allowed_cidr = "192.0.2.1/32"
  }
  expect_failures = [aws_vpc.main]
}

run "reject_legacy_root_api" {
  command = plan
  variables {
    root_api_public_allowed_cidr = "192.0.2.1/32"
  }
  expect_failures = [aws_vpc.main]
}

run "reject_legacy_track" {
  command = plan
  variables {
    track_public_allowed_cidr = "192.0.2.1/32"
  }
  expect_failures = [aws_vpc.main]
}
