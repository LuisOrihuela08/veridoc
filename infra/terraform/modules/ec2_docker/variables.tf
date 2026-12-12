variable "project_name" {
  description = "Prefijo del proyecto"
  type        = string
  default     = "veridoc"
}

variable "aws_region" {
  description = "Región AWS de despliegue"
  type        = string
  default     = "us-east-1"
}

variable "instance_type" {
  description = "Tipo de instancia EC2 (c7i-flex.large: 2 vCPU, 4 GB RAM)"
  type        = string
  default     = "c7i-flex.large"
}

variable "ecr_repository_url" {
  description = "URL del repositorio ECR del backend"
  type        = string
}

variable "ecr_repository_arn" {
  description = "ARN del repositorio ECR del backend"
  type        = string
}

variable "s3_bucket_name" {
  description = "Nombre del bucket S3 de documentos"
  type        = string
}

variable "s3_bucket_arn" {
  description = "ARN del bucket S3 de documentos"
  type        = string
}

variable "sqs_queue_name" {
  description = "Nombre de la cola principal SQS"
  type        = string
}

variable "sqs_queue_arn" {
  description = "ARN de la cola principal SQS"
  type        = string
}

variable "dynamodb_table_name" {
  description = "Nombre de la tabla DynamoDB"
  type        = string
}

variable "dynamodb_table_arn" {
  description = "ARN de la tabla DynamoDB"
  type        = string
}

variable "cors_allowed_origins" {
  description = "Orígenes permitidos por CORS en el backend Spring Boot"
  type        = list(string)
  default     = ["http://localhost:5173"]
}

variable "groq_api_key" {
  description = "API Key de Groq almacenada de forma segura en SSM Parameter Store"
  type        = string
  sensitive   = true
}

variable "tags" {
  description = "Etiquetas comunes para recursos AWS"
  type        = map(string)
  default     = {}
}
