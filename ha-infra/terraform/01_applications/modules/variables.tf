terraform {
  required_version = "1.17.3"

  required_providers {
    aws = {
      source                = "hashicorp/aws"
      version               = "6.75.0"
      configuration_aliases = [aws.us_east_1]
    }
  }
}

variable "public_zone_id" {
  description = "既存の Route 53 公開ホストゾーン ID"
  type        = string
  default     = ""
  nullable    = false

  validation {
    condition     = var.public_zone_id == "" || can(regex("^Z[A-Z0-9]+$", var.public_zone_id))
    error_message = "public_zone_id には /hostedzone/ を含めず公開ゾーンの ID を指定してください。"
  }
}

variable "environment_domain" {
  description = "環境名を含む公開ドメイン（例 dev.example.com）"
  type        = string
  default     = ""
  nullable    = false

  validation {
    condition = var.environment_domain == "" || (
      length(var.environment_domain) <= 64 - length("dashboard.") &&
      length(split(".", var.environment_domain)) >= 2 &&
      alltrue([for label in split(".", var.environment_domain) :
        can(regex("^[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?$", label))
      ])
    )
    error_message = "environment_domain は小文字の DNS 名で指定してください。ACM の主名 dashboard. を含めて最大 64 文字です。"
  }

  validation {
    condition     = (var.public_zone_id == "") == (var.environment_domain == "")
    error_message = "public_zone_id と environment_domain は両方指定するか、両方空にしてください。"
  }
}

variable "enable_public_certificates" {
  description = "ALB と管理画面の公開証明書を準備する。ALB の稼働状態とは独立"
  type        = bool
  default     = false
  nullable    = false

  validation {
    condition     = !var.enable_public_certificates || (var.public_zone_id != "" && var.environment_domain != "")
    error_message = "公開証明書を有効にするには public_zone_id と environment_domain が必要です。"
  }

  validation {
    condition     = var.enable_public_certificates || (var.existing_alb_certificate_arn == "" && var.existing_cloudfront_certificate_arn == "")
    error_message = "既存証明書を指定する場合も enable_public_certificates を true にしてください。"
  }
}

variable "existing_alb_certificate_arn" {
  description = "ALB 用の発行済み ACM 証明書 ARN。空なら有効化時に新規発行"
  type        = string
  default     = ""
  nullable    = false

  validation {
    condition     = var.existing_alb_certificate_arn == "" || can(regex("^arn:aws:acm:ap-northeast-1:[0-9]{12}:certificate/[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$", var.existing_alb_certificate_arn))
    error_message = "existing_alb_certificate_arn には ap-northeast-1 の ACM 証明書 ARN を指定してください。"
  }
}

variable "existing_cloudfront_certificate_arn" {
  description = "CloudFront 用の発行済み ACM 証明書 ARN。空なら有効化時に新規発行"
  type        = string
  default     = ""
  nullable    = false

  validation {
    condition     = var.existing_cloudfront_certificate_arn == "" || can(regex("^arn:aws:acm:us-east-1:[0-9]{12}:certificate/[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$", var.existing_cloudfront_certificate_arn))
    error_message = "existing_cloudfront_certificate_arn には us-east-1 の ACM 証明書 ARN を指定してください。"
  }
}

variable "enable_public_alb" {
  description = "既存の公開サブネットに共有 ALB を作成する"
  type        = bool
  default     = false
  nullable    = false

  validation {
    condition     = !var.enable_public_alb || (var.enable_public_certificates && var.az_count >= 2 && length(var.alb_ingress_cidrs) > 0)
    error_message = "共有 ALB には公開証明書、2 AZ 以上と alb_ingress_cidrs が必要です。"
  }

  validation {
    condition = alltrue([for count in local.api_ipv4_counts : count < pow(2, 32)]) && (
      !var.enable_public_alb || alltrue([
        for block in flatten(local.api_ipv4_ranges) : anytrue([
          for allowed in var.alb_ingress_cidrs : try(
            block.prefix >= tonumber(split("/", allowed)[1]) &&
            cidrhost("${block.address}/${split("/", allowed)[1]}", 0) == cidrhost(allowed, 0), false
          )
        ])
      ])
    )
    error_message = "管理 API と一般 API の全 IPv4 許可は禁止です。ALB 有効時は alb_ingress_cidrs の範囲内で指定してください。"
  }
}

variable "publish_alb_dns" {
  description = "ALB 有効時に対象ホストの公開 Alias を作成する"
  type        = bool
  default     = false
  nullable    = false
}

variable "alb_ingress_cidrs" {
  description = "ALB と Dashboard に接続を許可する IPv4 CIDR"
  type        = set(string)
  default     = []
  nullable    = false

  validation {
    condition = alltrue([
      for cidrs in [var.alb_ingress_cidrs, var.root_api_allowed_cidrs, var.api_allowed_cidrs] :
      length(cidrs) <= 30 && alltrue([
        for cidr in cidrs : can(cidrnetmask(cidr)) && try(cidrsubnet(cidr, 0, 0) == cidr, false)
      ])
    ])
    error_message = "各許可リストはネットワークアドレス形式の IPv4 CIDR を最大 30 件まで指定してください。"
  }
}

variable "root_api_allowed_cidrs" {
  description = "管理 API を利用する IPv4 CIDR。空なら非公開"
  type        = set(string)
  default     = []
  nullable    = false
}

variable "enable_public_api" {
  description = "一般 API を ALB の公開対象に含める"
  type        = bool
  default     = false
  nullable    = false

  validation {
    condition     = !var.enable_public_api || length(var.api_allowed_cidrs) > 0
    error_message = "一般 API の公開には api_allowed_cidrs が必要です。"
  }
}

variable "api_allowed_cidrs" {
  description = "一般 API を利用する IPv4 CIDR"
  type        = set(string)
  default     = []
  nullable    = false
}

variable "project_name" {
  description = "プロジェクト名"
  type        = string
  default     = "healthinfo-app"
}

variable "app_env" {
  description = "アプリケーションの環境名"
  type        = string
  default     = "dev"

  validation {
    condition     = contains(["dev", "stg", "prd"], var.app_env)
    error_message = "app_envはdev、stg、prdのいずれかを指定してください。"
  }
}

variable "allow_dev_bucket_cleanup" {
  description = "dev の共用 S3 バケットを削除するときに、その中身の削除も許可する"
  type        = bool
  default     = false
  nullable    = false

  validation {
    condition     = !var.allow_dev_bucket_cleanup || var.app_env == "dev"
    error_message = "共用 S3 の一括削除は dev でだけ許可できます。"
  }
}

variable "enable_bastion" {
  description = "DB 初期設定・接続用の踏み台を一時的に作成する"
  type        = bool
  default     = false
  nullable    = false
}

variable "vpc_cidr" {
  description = "VPCに割り当てるCIDR"
  type        = string
  default     = "10.0.0.0/16"
}

variable "https_egress_cidrs" {
  description = "HTTPS送信先のIPv4 CIDR。ECS共通、Javaアプリの追加分、踏み台に分けて指定する"
  type = object({
    ecs     = set(string)
    java    = set(string)
    bastion = set(string)
  })
  nullable = false

  validation {
    condition = try(
      length(var.https_egress_cidrs.ecs) > 0 && (!var.enable_bastion || length(var.https_egress_cidrs.bastion) > 0) &&
      alltrue([
        for cidr in setunion(var.https_egress_cidrs.ecs, var.https_egress_cidrs.java, var.https_egress_cidrs.bastion) :
        can(cidrnetmask(cidr)) && cidrsubnet(cidr, 0, 0) == cidr && tonumber(split("/", cidr)[1]) >= 8
      ]), false
    )
    error_message = "HTTPS 送信先はネットワークアドレス形式の IPv4 CIDR（/8〜/32）で、ecs と有効な踏み台に各 1 件以上指定してください。"
  }
}

variable "az_count" {
  description = "AZ数"
  type        = number
  default     = 2
}

variable "public_subnet_cidrs" {
  description = "アプリ用サブネットのCIDR"
  type        = list(string)
  default     = ["10.0.0.0/24", "10.0.1.0/24"]
}

variable "private_db_subnet_cidrs" {
  description = "DB用サブネットのCIDR"
  type        = list(string)
  default     = ["10.0.2.0/24", "10.0.3.0/24"]
}

variable "db_name" {
  description = "DB名"
  type        = string
  default     = "work3g"
}

variable "db_engine_version" {
  description = "RDS MySQLエンジンバージョン"
  type        = string
  default     = "9.7.4"
}

variable "db_allow_major_version_upgrade" {
  description = "既存RDSのメジャーバージョン更新を許可するか。移行検証後に明示的に有効化します。"
  type        = bool
  default     = false
}

variable "db_instance_class" {
  description = "RDSインスタンスクラス"
  type        = string
  default     = "db.t3.micro"
}

variable "db_master_username" {
  description = "RDSマスターユーザ名"
  type        = string
  default     = "healthapp_master"
}

variable "db_master_password_parameter_version" {
  description = "RDSマスターパスワードのSSM SecureStringバージョン。0を指定すると最新バージョンを使用します。"
  type        = number
  default     = 1
}

variable "db_app_username" {
  description = "ha-dashboardおよびha-apiで使用するアプリケーションDBユーザ名"
  type        = string
  default     = "app_user"
}

variable "api_log_queue_name" {
  description = "API通信ログ用のSQS FIFOキュー名"
  type        = string
  default     = "dev_api_log.fifo"

  validation {
    condition     = can(regex("\\.fifo$", var.api_log_queue_name))
    error_message = "api_log_queue_nameは.fifoで終わる必要があります。"
  }
}

variable "app_ssm_parameter_prefix" {
  description = "アプリケーションタスクが読み込むSSM Parameter Storeのパスプレフィックス"
  type        = string
  default     = "/dev"
}

variable "bastion_ssh_allowed_cidr" {
  description = "BastionへのSSHを許可するCIDR。SSM Session ManagerではSSHは不要です。"
  type        = string
  default     = "127.0.0.1/32"
}

variable "bastion_instance_type" {
  description = "BastionのEC2インスタンスタイプ"
  type        = string
  default     = "t3.micro"
}

variable "bastion_key_name" {
  description = "BastionへのSSHに使用する既存EC2キーペア名（任意）"
  type        = string
  default     = ""
}

variable "dashboard_desired_count" {
  description = "ha-dashboard ECSサービスの初期希望タスク数"
  type        = number
  default     = 0
}

variable "api_desired_count" {
  description = "ha-api ECSサービスの初期希望タスク数"
  type        = number
  default     = 0
}

variable "api_public_allowed_cidr" {
  description = "旧タスク直接公開用。移行確認のため空文字だけを受け付ける"
  type        = string
  default     = ""
  nullable    = false
}

variable "track_desired_count" {
  description = "ha-track ECSサービスの初期希望タスク数"
  type        = number
  default     = 0
}

variable "track_public_allowed_cidr" {
  description = "旧タスク直接公開用。移行確認のため空文字だけを受け付ける"
  type        = string
  default     = ""
  nullable    = false
}

variable "track_django_allowed_hosts" {
  description = "Track の許可ホスト（カンマ区切り）。空なら Cloud Map 名だけを許可し、指定時も内部名を必須とします。"
  type        = string
  default     = ""
  nullable    = false

  validation {
    condition = var.track_django_allowed_hosts == "" || (
      contains(split(",", var.track_django_allowed_hosts), local.track_internal_hostname) &&
      !contains(split(",", var.track_django_allowed_hosts), "*")
    )
    error_message = "track_django_allowed_hosts は空にするか、Batch が使う ${local.track_internal_hostname} を含めてください。全ホストを許可する * は使えません。"
  }
}

variable "root_api_desired_count" {
  description = "ha-root-api ECSサービスの初期希望タスク数"
  type        = number
  default     = 0
}

variable "root_api_public_allowed_cidr" {
  description = "旧タスク直接公開用。移行確認のため空文字だけを受け付ける"
  type        = string
  default     = ""
  nullable    = false
}

variable "enable_root_front" {
  description = "管理画面用に専用 S3、OAC と CloudFront を作成する"
  type        = bool
  default     = false
  nullable    = false

  validation {
    condition     = !var.enable_root_front || var.enable_public_certificates
    error_message = "管理画面の配信には enable_public_certificates と米国東部の証明書が必要です。"
  }
}

variable "publish_root_front_dns" {
  description = "管理画面の配信が有効な場合に公開 Alias を作成する"
  type        = bool
  default     = false
  nullable    = false
}

variable "root_front_url" {
  description = "管理画面の HTTPS オリジン。環境ドメイン指定時は公開名から自動設定"
  type        = string
  default     = ""
  nullable    = false

  validation {
    condition = var.root_front_url == "" || (
      can(regex("^https://([a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?\\.)+[a-z]{2,}$", var.root_front_url)) &&
      !endswith(var.root_front_url, ".localhost") &&
      (var.environment_domain == "" || var.root_front_url == "https://root.${var.environment_domain}")
    )
    error_message = "root_front_url は末尾の / を含まない HTTPS オリジンです。環境ドメイン指定時は空または正規の管理画面オリジンを指定してください。"
  }
}

variable "ai_health" {
  description = "dev の AI 健康分析。実通信時は検証済み入力上界・単価・通知先を指定する"
  type = object({
    enabled              = optional(bool, false)
    stub                 = optional(bool, false)
    model_id             = optional(string, "jp.amazon.nova-2-lite-v1:0")
    allowed_model_ids    = optional(set(string), ["jp.amazon.nova-2-lite-v1:0"])
    connect_timeout_ms   = optional(number, 3000)
    socket_timeout_ms    = optional(number, 25000)
    attempt_timeout_ms   = optional(number, 30000)
    call_timeout_ms      = optional(number, 35000)
    max_attempts         = optional(number, 1)
    max_input_tokens     = optional(number, 3000)
    max_output_tokens    = optional(number, 1000)
    manual_daily_limit   = optional(number, 5)
    daily_limit          = optional(number, 100)
    batch_limit          = optional(number, 100)
    monthly_budget_usd   = optional(number, 5)
    log_retention_days   = optional(number, 1)
    cost_alarm_percent   = optional(number, 10)
    budget_emails        = optional(set(string), [])
    existing_budget_name = optional(string, "")
    actual_percentages   = optional(set(number), [80, 100])
    forecast_percentage  = optional(number, 100)
    input_bound = optional(object({
      model_id        = string
      prompt_version  = string
      overhead_tokens = number
    }))
    price = optional(object({
      model_id           = string
      version            = string
      valid_from         = string
      valid_until        = optional(string)
      input_rate         = number
      output_rate        = number
      max_additional_usd = optional(number, 0)
    }))
  })
  default  = {}
  nullable = false

  validation {
    condition = !var.ai_health.enabled || (
      var.app_env == "dev" && !var.bootstrap_ecs_services &&
      data.aws_region.current.region == "ap-northeast-1" && data.aws_partition.current.partition == "aws"
    )
    error_message = "AI 健康分析は初期構築後の dev、東京リージョンでのみ有効にできます。"
  }

  validation {
    condition = (
      contains(var.ai_health.allowed_model_ids, var.ai_health.model_id) &&
      alltrue([for id in var.ai_health.allowed_model_ids : contains(keys(local.bedrock_models), id)]) &&
      var.ai_health.max_output_tokens <= try(local.bedrock_models[var.ai_health.model_id].max_output, 0)
    )
    error_message = "アプリが対応する国内経路のみ許可し、選択したモデルと出力上限を確認してください。"
  }

  validation {
    condition = (
      alltrue([for n in [
        var.ai_health.connect_timeout_ms, var.ai_health.socket_timeout_ms, var.ai_health.attempt_timeout_ms,
        var.ai_health.call_timeout_ms, var.ai_health.max_attempts, var.ai_health.max_input_tokens,
        var.ai_health.max_output_tokens, var.ai_health.manual_daily_limit, var.ai_health.daily_limit, var.ai_health.batch_limit
      ] : n > 0 && n <= 2147483647 && floor(n) == n]) &&
      max(var.ai_health.connect_timeout_ms, var.ai_health.socket_timeout_ms) <= var.ai_health.attempt_timeout_ms &&
      var.ai_health.attempt_timeout_ms <= var.ai_health.call_timeout_ms && var.ai_health.max_attempts <= 3 &&
      var.ai_health.batch_limit <= 100 &&
      contains([1, 3, 5, 7, 14, 30, 60, 90, 120, 150, 180, 365, 400, 545, 731, 1096, 1827, 2192, 2557, 2922, 3288, 3653], var.ai_health.log_retention_days)
    )
    error_message = "タイムアウトの順序、総試行1〜3回、トークン数、処理人数1〜100、回数とログ保持日数を確認してください。"
  }

  validation {
    condition = !var.ai_health.enabled || var.ai_health.stub || try(
      var.ai_health.input_bound.model_id == var.ai_health.model_id &&
      can(regex("^[A-Za-z0-9._-]{1,64}$", var.ai_health.input_bound.prompt_version)) &&
      var.ai_health.input_bound.overhead_tokens > 0 &&
      floor(var.ai_health.input_bound.overhead_tokens) == var.ai_health.input_bound.overhead_tokens &&
      var.ai_health.input_bound.overhead_tokens < var.ai_health.max_input_tokens &&
      var.ai_health.price.model_id == var.ai_health.model_id &&
      can(regex("^[A-Za-z0-9._-]{1,64}$", var.ai_health.price.version)) &&
      can(timeadd("${var.ai_health.price.valid_from}+09:00", "0s")) &&
      (var.ai_health.price.valid_until == null ? true : timecmp("${var.ai_health.price.valid_from}+09:00", "${var.ai_health.price.valid_until}+09:00") < 0) &&
      var.ai_health.price.input_rate > 0 && var.ai_health.price.output_rate > 0 &&
      alltrue([for amount in [var.ai_health.price.input_rate, var.ai_health.price.output_rate, var.ai_health.price.max_additional_usd] :
        amount >= 0 && amount < 1e12 && floor(amount * 1e12) == amount * 1e12
      ]), false
    )
    error_message = "実通信には選択モデルに一致する入力上界と、USD 単価・版・適用日時（日本時間）が必要です。"
  }

  validation {
    condition = (
      var.ai_health.monthly_budget_usd > 0 && var.ai_health.monthly_budget_usd < 1e12 &&
      floor(var.ai_health.monthly_budget_usd * 1e12) == var.ai_health.monthly_budget_usd * 1e12 &&
      length(var.ai_health.actual_percentages) >= 1 && length(var.ai_health.actual_percentages) <= 4 &&
      alltrue([for n in concat(tolist(var.ai_health.actual_percentages), [var.ai_health.forecast_percentage, var.ai_health.cost_alarm_percent]) :
        n > 0 && n <= 100
      ]) &&
      length(var.ai_health.budget_emails) <= 10 &&
      alltrue([for email in var.ai_health.budget_emails : can(regex("^[^@[:space:]]+@[^@[:space:]]+[.][^@[:space:]]+$", email))]) &&
      !(length(var.ai_health.budget_emails) > 0 && var.ai_health.existing_budget_name != "") &&
      (!var.ai_health.enabled || var.ai_health.stub || (
        (var.nutrition_import != null || var.batch_alarm_topic_arn != "") &&
        (length(var.ai_health.budget_emails) > 0 || trimspace(var.ai_health.existing_budget_name) != "")
      ))
    )
    error_message = "実通信には運用 SNS と予算監視が必要です。正の予算・閾値を指定し、通知メールと既存予算名は併用しないでください。"
  }
}

variable "batch_schedules" {
  description = "dev の定期起動。省略したジョブは停止し、時刻は日本時間で指定する"
  type = map(object({
    enabled             = optional(bool, false)
    schedule_expression = optional(string)
  }))
  default  = {}
  nullable = false

  validation {
    condition = alltrue([for key, entry in var.batch_schedules :
      contains(keys(local.batch_jobs), key) && entry != null &&
      (try(entry.schedule_expression, null) == null || can(regex(local.batch_cron, entry.schedule_expression)))
    ])
    error_message = "定期実行対象の識別子と有効な cron 式を指定してください。"
  }

  validation {
    condition = !anytrue([for entry in var.batch_schedules : try(entry.enabled, false)]) || (
      var.app_env == "dev" && !var.bootstrap_ecs_services && var.image_tag != "dev" &&
      (var.nutrition_import != null || var.batch_alarm_topic_arn != "")
    )
    error_message = "定期実行には初期構築後の dev、配布済みの image_tag、食品用通知または batch_alarm_topic_arn が必要です。"
  }

  validation {
    condition = var.ai_health.enabled || !anytrue([
      for key in keys(local.ai_analysis_types) : try(var.batch_schedules[key].enabled, false)
    ])
    error_message = "週・月の定期分析を受け付けるには ai_health.enabled が必要です。"
  }
}

variable "batch_alarm_topic_arn" {
  description = "食品用通知を構成しない場合の Slack 連携済み SNS トピック ARN"
  type        = string
  default     = ""
  nullable    = false

  validation {
    condition = var.batch_alarm_topic_arn == "" || can(regex(
      "^arn:aws:sns:ap-northeast-1:${data.aws_caller_identity.current.account_id}:[A-Za-z0-9_-]{1,256}$",
      var.batch_alarm_topic_arn
    ))
    error_message = "同一アカウント・東京リージョンの標準 SNS トピック ARN を指定してください。"
  }
}

variable "nutrition_import" {
  description = "dev の食品用リソース。enabled は取込と配置権限のみを切り替える"
  type = object({
    upload_role_name    = string
    slack_team_id       = string
    slack_channel_id    = string
    enabled             = optional(bool, false)
    schedule_expression = optional(string, "cron(0 1 * * ? *)")
  })
  default = null

  validation {
    condition = var.nutrition_import == null ? true : (
      var.app_env == "dev" && !var.bootstrap_ecs_services && var.image_tag != "dev" &&
      can(regex(local.batch_cron, var.nutrition_import.schedule_expression)) &&
      can(regex("^[a-zA-Z0-9+=,.@_-]{1,64}$", var.nutrition_import.upload_role_name)) &&
      can(regex("^T[A-Z0-9]{8,}$", var.nutrition_import.slack_team_id)) &&
      can(regex("^[CG][A-Z0-9]{8,}$", var.nutrition_import.slack_channel_id))
    )
    error_message = "食品取込には初期構築後の dev、配布済み Batch タグ、配置専用ロール名と専用 Slack 通知先を指定してください。"
  }
}

variable "image_tag" {
  description = "Batch の ECR タグ。既存環境の dev は初回切り替えまで使用する"
  type        = string
  default     = "dev"
  nullable    = false

  validation {
    condition     = can(regex("^[A-Za-z0-9_][A-Za-z0-9_.-]{0,127}$", var.image_tag))
    error_message = "Batch のイメージタグを指定してください。"
  }
}

variable "bootstrap_ecs_services" {
  description = "常駐 ECS サービスの新規作成時のみ、配布済みイメージの参照を省略する"
  type        = bool
  default     = false
  nullable    = false

  validation {
    condition = !var.bootstrap_ecs_services || alltrue([
      for count_value in [var.dashboard_desired_count, var.api_desired_count, var.track_desired_count, var.root_api_desired_count] :
      count_value == 0
    ])
    error_message = "初回作成時は常駐サービスの希望タスク数をすべて 0 にしてください。"
  }
}

variable "health_info_dashboard_url" {
  description = "Dashboard の公開 HTTPS URL。環境ドメイン指定時は空で自動設定"
  type        = string
  default     = ""
  nullable    = false

  validation {
    condition = var.health_info_dashboard_url == "" || (
      can(regex("^https://([a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?[.])+[a-z]{2,63}/$", var.health_info_dashboard_url)) &&
      (var.environment_domain == "" || var.health_info_dashboard_url == "https://dashboard.${var.environment_domain}/")
    )
    error_message = "health_info_dashboard_url は末尾 / 付きの HTTPS URL を指定してください。環境ドメイン指定時は dashboard の公開 URL に一致させてください。"
  }
}

variable "athena_result_expiration_days" {
  description = "Athena query結果をS3に保持する日数"
  type        = number
  default     = 7

  validation {
    condition     = var.athena_result_expiration_days >= 1
    error_message = "athena_result_expiration_daysは1以上にしてください。"
  }
}
