output "topic_arn" {
  description = "ARN del tópico SNS de alertas"
  value       = aws_sns_topic.manual_review_alerts.arn
}

output "topic_name" {
  description = "Nombre del tópico SNS de alertas"
  value       = aws_sns_topic.manual_review_alerts.name
}
