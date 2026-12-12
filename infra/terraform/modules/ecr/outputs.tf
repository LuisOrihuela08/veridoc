output "repository_url" {
  description = "URL del repositorio ECR (para docker push/pull)"
  value       = aws_ecr_repository.backend.repository_url
}

output "repository_arn" {
  description = "ARN del repositorio ECR"
  value       = aws_ecr_repository.backend.arn
}

output "repository_name" {
  description = "Nombre del repositorio ECR"
  value       = aws_ecr_repository.backend.name
}
