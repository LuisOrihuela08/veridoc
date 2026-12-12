output "queue_url" {
  description = "URL de la cola principal SQS"
  value       = aws_sqs_queue.processing.url
}

output "queue_arn" {
  description = "ARN de la cola principal SQS"
  value       = aws_sqs_queue.processing.arn
}

output "queue_name" {
  description = "Nombre de la cola principal SQS"
  value       = aws_sqs_queue.processing.name
}

output "dlq_url" {
  description = "URL de la Dead-Letter Queue"
  value       = aws_sqs_queue.dlq.url
}

output "dlq_arn" {
  description = "ARN de la Dead-Letter Queue"
  value       = aws_sqs_queue.dlq.arn
}
