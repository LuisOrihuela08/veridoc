terraform {
  required_version = ">= 1.6.0"

  # Configurado dinámicamente en cd.yml vía -backend-config para que deploy y destroy compartan el mismo estado
  backend "s3" {}

  required_providers {
    aws = {
      source  = "hashicorp/aws"
      version = "~> 5.0"
    }
    random = {
      source  = "hashicorp/random"
      version = "~> 3.6"
    }
  }
}

provider "aws" {
  region = var.aws_region

  default_tags {
    tags = local.common_tags
  }
}

locals {
  common_tags = {
    Project     = var.project_name
    Environment = var.environment
    ManagedBy   = "Terraform"
  }
}

resource "random_id" "bucket_suffix" {
  byte_length = 4
}

# ==============================================================================
# 1. Datos y Mensajeria
# ==============================================================================
module "dynamodb" {
  source     = "./modules/dynamodb"
  table_name = var.dynamodb_table_name
  tags       = local.common_tags
}

module "sqs_dlq" {
  source     = "./modules/sqs_dlq"
  queue_name = "${var.project_name}-processing-queue"
  dlq_name   = "${var.project_name}-dlq"
  tags       = local.common_tags
}

module "sns" {
  source      = "./modules/sns"
  topic_name  = "${var.project_name}-manual-review-alerts"
  alert_email = var.alert_email
  tags        = local.common_tags
}

module "s3_eventbridge" {
  source               = "./modules/s3_eventbridge"
  bucket_name          = "${var.project_name}-documents-${var.environment}-${random_id.bucket_suffix.hex}"
  cors_allowed_origins = var.cors_allowed_origins
  force_destroy        = true
  tags                 = local.common_tags
}

# ==============================================================================
# 2. Orquestacion: EventBridge (prefix raw/) -> AWS Step Functions
# ==============================================================================
module "step_functions" {
  source              = "./modules/step_functions"
  project_name        = var.project_name
  s3_bucket_name      = module.s3_eventbridge.bucket_name
  dynamodb_table_name = module.dynamodb.table_name
  dynamodb_table_arn  = module.dynamodb.table_arn
  sqs_queue_url       = module.sqs_dlq.queue_url
  sqs_queue_arn       = module.sqs_dlq.queue_arn
  sqs_dlq_url         = module.sqs_dlq.dlq_url
  sqs_dlq_arn         = module.sqs_dlq.dlq_arn
  sns_topic_arn       = module.sns.topic_arn
  tags                = local.common_tags
}

# ==============================================================================
# 3. Computo y HTTPS: ECR -> EC2 Docker (SSM sin SSH) -> CloudFront HTTPS
# ==============================================================================
module "ecr" {
  source          = "./modules/ecr"
  repository_name = "${var.project_name}-backend"
  force_delete    = true
  tags            = local.common_tags
}

module "ec2_docker" {
  source               = "./modules/ec2_docker"
  project_name         = var.project_name
  aws_region           = var.aws_region
  instance_type        = var.instance_type
  ecr_repository_url   = module.ecr.repository_url
  ecr_repository_arn   = module.ecr.repository_arn
  s3_bucket_name       = module.s3_eventbridge.bucket_name
  s3_bucket_arn        = module.s3_eventbridge.bucket_arn
  sqs_queue_name       = module.sqs_dlq.queue_name
  sqs_queue_arn        = module.sqs_dlq.queue_arn
  dynamodb_table_name  = module.dynamodb.table_name
  dynamodb_table_arn   = module.dynamodb.table_arn
  cors_allowed_origins = var.cors_allowed_origins
  groq_api_key         = var.groq_api_key
  tags                 = local.common_tags
}

module "cloudfront_api" {
  source         = "./modules/cloudfront_api"
  project_name   = var.project_name
  ec2_public_dns = module.ec2_docker.public_dns
  tags           = local.common_tags
}

# ==============================================================================
# 4. Frontend Hosting: AWS Amplify (despliegue directo ZIP desde cd.yml, sin PAT)
# ==============================================================================
module "amplify_frontend" {
  source       = "./modules/amplify_frontend"
  project_name = var.project_name
  branch_name  = var.amplify_branch_name
  tags         = local.common_tags
}
