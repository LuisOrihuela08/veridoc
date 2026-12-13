output "api_https_url" {
  description = "URL HTTPS de CloudFront para el backend"
  value       = module.cloudfront_api.api_base_url
}

output "frontend_https_url" {
  description = "URL HTTPS pública del frontend desplegado en AWS Amplify"
  value       = module.amplify_frontend.frontend_url
}

output "amplify_app_id" {
  description = "ID de la aplicación en AWS Amplify"
  value       = module.amplify_frontend.app_id
}

output "cloudfront_distribution_id" {
  description = "ID de la distribución CloudFront"
  value       = module.cloudfront_api.distribution_id
}

output "ec2_instance_id" {
  description = "ID de la instancia EC2 (objetivo de aws ssm send-command en cd.yml)"
  value       = module.ec2_docker.instance_id
}

output "ecr_repository_url" {
  description = "URL del repositorio Amazon ECR"
  value       = module.ecr.repository_url
}

output "s3_bucket_name" {
  description = "Nombre del bucket S3 de VeriDoc"
  value       = module.s3_eventbridge.bucket_name
}

output "dynamodb_table_name" {
  description = "Nombre de la tabla DynamoDB"
  value       = module.dynamodb.table_name
}

output "sqs_queue_url" {
  description = "URL de la cola principal SQS"
  value       = module.sqs_dlq.queue_url
}

output "sqs_dlq_url" {
  description = "URL de la Dead-Letter Queue"
  value       = module.sqs_dlq.dlq_url
}

output "sns_topic_arn" {
  description = "ARN del tópico SNS de alertas"
  value       = module.sns.topic_arn
}

output "state_machine_arn" {
  description = "ARN de la máquina de estados Step Functions"
  value       = module.step_functions.state_machine_arn
}
