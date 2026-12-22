locals {
  alb_targets = {
    dashboard = {
      enabled           = true
      cidrs             = var.alb_ingress_cidrs
      priority          = 100
      security_group_id = aws_security_group.dashboard_ingress.id
      port              = local.dashboard_container_port
      base_path         = "/"
      health_path       = "/healthz"
      grace_seconds     = 300 # Flyway の実行を含む。No.5 の対応イメージを配布してから有効化する。
    }
    root_api = {
      enabled           = length(var.root_api_allowed_cidrs) > 0
      cidrs             = var.root_api_allowed_cidrs
      priority          = 200
      security_group_id = aws_security_group.root_api_task.id
      port              = local.root_api_container_port
      base_path         = "/api/root/"
      health_path       = "/actuator/health/liveness"
      grace_seconds     = 120
    }
    api = {
      enabled           = var.enable_public_api
      cidrs             = var.api_allowed_cidrs
      priority          = 300
      security_group_id = aws_security_group.api_task.id
      port              = local.api_alb_port
      base_path         = "/api/"
      health_path       = "/actuator/health/liveness"
      grace_seconds     = 120
    }
  }
  alb_services = {
    for name, target in local.alb_targets : name => target
    if var.enable_public_alb && target.enabled && local.certificates_enabled
  }

  # 1 条件につき最大 3 件。Host とパスを含めて 1 ルール最大 5 件に収める。
  alb_routes = merge([
    for name, target in local.alb_services : {
      for index, cidrs in chunklist(sort(target.cidrs), 3) : "${name}-${index}" => {
        service  = name
        host     = local.public_fqdns[name]
        path     = "${target.base_path}*"
        cidrs    = cidrs
        priority = target.priority + index
      }
    }
  ]...)
}

resource "aws_lb" "public" {
  count = var.enable_public_alb ? 1 : 0

  name                       = "${local.resource_dns_label}-public"
  internal                   = false
  load_balancer_type         = "application"
  ip_address_type            = "ipv4"
  subnets                    = aws_subnet.public[*].id
  security_groups            = [aws_security_group.public_alb[0].id]
  drop_invalid_header_fields = true
  xff_header_processing_mode = "append"
  enable_xff_client_port     = false

  depends_on = [aws_route_table_association.public]

  lifecycle {
    precondition {
      condition     = length(distinct(local.az_names)) >= 2
      error_message = "共有 ALB には異なる 2 AZ 以上の公開サブネットが必要です。"
    }
  }
}

resource "aws_lb_target_group" "public" {
  for_each = local.alb_services

  name_prefix = "app-"
  target_type = "ip"
  protocol    = "HTTP"
  port        = each.value.port
  vpc_id      = aws_vpc.main.id

  health_check {
    protocol = "HTTP"
    port     = "traffic-port"
    path     = each.value.health_path
    matcher  = "200"
  }

  tags = { Name = "${local.resource_prefix}-${each.key}" }

  lifecycle {
    create_before_destroy = true
  }
}

resource "aws_lb_listener" "public" {
  for_each = var.enable_public_alb ? { http = 80, https = 443 } : {}

  load_balancer_arn = aws_lb.public[0].arn
  port              = each.value
  protocol          = upper(each.key)
  ssl_policy        = each.key == "https" ? "ELBSecurityPolicy-TLS13-1-2-2021-06" : null
  certificate_arn   = each.key == "https" ? local.alb_certificate_arn : null

  default_action {
    type = "fixed-response"
    fixed_response {
      content_type = "text/plain"
      status_code  = "404"
    }
  }
}

# ターゲットへの直接の正常性確認だけを許可し、公開リスナーでは遮断する。
resource "aws_lb_listener_rule" "deny_health" {
  for_each = aws_lb_listener.public

  listener_arn = each.value.arn
  priority     = 1

  action {
    type = "fixed-response"
    fixed_response {
      content_type = "text/plain"
      status_code  = "404"
    }
  }

  condition {
    path_pattern {
      values = ["/healthz*", "/actuator*"]
    }
  }
}

resource "aws_lb_listener_rule" "http" {
  for_each = local.alb_routes

  listener_arn = aws_lb_listener.public["http"].arn
  priority     = each.value.priority

  action {
    type = "redirect"
    redirect {
      host        = each.value.host
      port        = "443"
      protocol    = "HTTPS"
      status_code = "HTTP_301"
    }
  }

  condition {
    host_header {
      values = [each.value.host]
    }
  }
  condition {
    source_ip {
      values = each.value.cidrs
    }
  }
  condition {
    path_pattern {
      values = [each.value.path]
    }
  }

  depends_on = [aws_lb_listener_rule.deny_health]
}

resource "aws_lb_listener_rule" "https" {
  for_each = local.alb_routes

  listener_arn = aws_lb_listener.public["https"].arn
  priority     = each.value.priority

  action {
    type             = "forward"
    target_group_arn = aws_lb_target_group.public[each.value.service].arn
  }

  condition {
    host_header {
      values = [each.value.host]
    }
  }
  condition {
    source_ip {
      values = each.value.cidrs
    }
  }
  condition {
    path_pattern {
      values = [each.value.path]
    }
  }

  depends_on = [aws_lb_listener_rule.deny_health]
}

resource "aws_route53_record" "alb" {
  for_each = var.publish_alb_dns ? local.alb_services : {}

  zone_id         = data.aws_route53_zone.public[0].zone_id
  name            = local.public_fqdns[each.key]
  type            = "A"
  allow_overwrite = false

  alias {
    name                   = aws_lb.public[0].dns_name
    zone_id                = aws_lb.public[0].zone_id
    evaluate_target_health = true
  }

  depends_on = [aws_ecs_service.dashboard, aws_ecs_service.api, aws_ecs_service.root_api, aws_lb_listener_rule.http]
}
