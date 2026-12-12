output "distribution_id" {
  description = "ID de la distribución CloudFront"
  value       = aws_cloudfront_distribution.api.id
}

output "domain_name" {
  description = "Dominio HTTPS de CloudFront"
  value       = aws_cloudfront_distribution.api.domain_name
}

output "api_base_url" {
  description = "URL base HTTPS lista para configurar en el frontend (AWS Amplify)"
  value       = "https://${aws_cloudfront_distribution.api.domain_name}"
}
