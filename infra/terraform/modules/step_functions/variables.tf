variable "project_name" {
  description = "Prefijo del proyecto para nombrar recursos"
  type        = string
  default     = "veridoc"
}

variable "s3_bucket_name" {
  description = "Nombre del bucket S3 monitoreado por EventBridge"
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

variable "sqs_queue_url" {
  description = "URL de la cola principal SQS"
  type        = string
}

variable "sqs_queue_arn" {
  description = "ARN de la cola principal SQS"
  type        = string
}

variable "sqs_dlq_url" {
  description = "URL de la Dead-Letter Queue"
  type        = string
}

variable "sqs_dlq_arn" {
  description = "ARN de la Dead-Letter Queue"
  type        = string
}

variable "sns_topic_arn" {
  description = "ARN del tópico SNS de alertas"
  type        = string
}

variable "tags" {
  description = "Etiquetas comunes para recursos AWS"
  type        = map(string)
  default     = {}
}
