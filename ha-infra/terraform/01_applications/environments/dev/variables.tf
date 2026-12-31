variable "aws_region" {
  description = "デプロイ先AWSリージョン"
  type        = string
  default     = "ap-northeast-1"
}

variable "public_zone_id" {
  description = "既存の Route 53 公開ホストゾーン ID"
  type        = string
  default     = ""
  nullable    = false
}

variable "environment_domain" {
  description = "環境名を含む公開ドメイン（例 dev.example.com）"
  type        = string
  default     = ""
  nullable    = false
}

variable "enable_public_certificates" {
  description = "ALB と管理画面の公開証明書を準備する。ALB の稼働状態とは独立"
  type        = bool
  default     = false
  nullable    = false
}

variable "existing_alb_certificate_arn" {
  description = "ALB 用の発行済み ACM 証明書 ARN。空なら有効化時に新規発行"
  type        = string
  default     = ""
  nullable    = false
}

variable "existing_cloudfront_certificate_arn" {
  description = "CloudFront 用の発行済み ACM 証明書 ARN。空なら有効化時に新規発行"
  type        = string
  default     = ""
  nullable    = false
}

variable "enable_public_alb" {
  description = "既存の公開サブネットに共有 ALB を作成する"
  type        = bool
  default     = false
  nullable    = false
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
    condition     = var.app_env == "dev"
    error_message = "dev 専用の state と削除手順を使うため、app_env には dev を指定してください。"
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
}

variable "batch_schedules" {
  description = "dev の定期起動。省略したジョブは停止し、時刻は日本時間で指定する"
  type = map(object({
    enabled             = optional(bool, false)
    schedule_expression = optional(string)
  }))
  default  = {}
  nullable = false
}

variable "batch_alarm_topic_arn" {
  description = "食品用通知を構成しない場合の Slack 連携済み SNS トピック ARN"
  type        = string
  default     = ""
  nullable    = false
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
