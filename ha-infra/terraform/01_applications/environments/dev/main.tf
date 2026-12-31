module "application" {
  source = "../../modules"

  providers = {
    aws           = aws
    aws.us_east_1 = aws.us_east_1
  }

  public_zone_id                      = var.public_zone_id
  environment_domain                  = var.environment_domain
  enable_public_certificates          = var.enable_public_certificates
  existing_alb_certificate_arn        = var.existing_alb_certificate_arn
  existing_cloudfront_certificate_arn = var.existing_cloudfront_certificate_arn

  enable_root_front      = var.enable_root_front
  publish_root_front_dns = var.publish_root_front_dns

  enable_public_alb      = var.enable_public_alb
  publish_alb_dns        = var.publish_alb_dns
  alb_ingress_cidrs      = var.alb_ingress_cidrs
  root_api_allowed_cidrs = var.root_api_allowed_cidrs
  enable_public_api      = var.enable_public_api
  api_allowed_cidrs      = var.api_allowed_cidrs

  project_name                         = var.project_name
  app_env                              = var.app_env
  allow_dev_bucket_cleanup             = var.allow_dev_bucket_cleanup
  enable_bastion                       = var.enable_bastion
  vpc_cidr                             = var.vpc_cidr
  https_egress_cidrs                   = var.https_egress_cidrs
  az_count                             = var.az_count
  public_subnet_cidrs                  = var.public_subnet_cidrs
  private_db_subnet_cidrs              = var.private_db_subnet_cidrs
  db_name                              = var.db_name
  db_engine_version                    = var.db_engine_version
  db_allow_major_version_upgrade       = var.db_allow_major_version_upgrade
  db_instance_class                    = var.db_instance_class
  db_master_username                   = var.db_master_username
  db_master_password_parameter_version = var.db_master_password_parameter_version
  db_app_username                      = var.db_app_username
  api_log_queue_name                   = var.api_log_queue_name
  app_ssm_parameter_prefix             = var.app_ssm_parameter_prefix
  bastion_ssh_allowed_cidr             = var.bastion_ssh_allowed_cidr
  bastion_instance_type                = var.bastion_instance_type
  bastion_key_name                     = var.bastion_key_name
  dashboard_desired_count              = var.dashboard_desired_count
  api_desired_count                    = var.api_desired_count
  api_public_allowed_cidr              = var.api_public_allowed_cidr
  track_desired_count                  = var.track_desired_count
  track_public_allowed_cidr            = var.track_public_allowed_cidr
  track_django_allowed_hosts           = var.track_django_allowed_hosts
  root_api_desired_count               = var.root_api_desired_count
  root_api_public_allowed_cidr         = var.root_api_public_allowed_cidr
  root_front_url                       = var.root_front_url
  image_tag                            = var.image_tag
  ai_health                            = var.ai_health
  batch_schedules                      = var.batch_schedules
  batch_alarm_topic_arn                = var.batch_alarm_topic_arn
  nutrition_import                     = var.nutrition_import
  bootstrap_ecs_services               = var.bootstrap_ecs_services
  health_info_dashboard_url            = var.health_info_dashboard_url
  athena_result_expiration_days        = var.athena_result_expiration_days
}

moved {
  from = module.healthinfo
  to   = module.application
}
