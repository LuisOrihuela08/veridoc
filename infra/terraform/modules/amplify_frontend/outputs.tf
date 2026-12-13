output "app_id" {
  description = "ID de la aplicación en AWS Amplify"
  value       = aws_amplify_app.frontend.id
}

output "default_domain" {
  description = "Dominio por defecto de AWS Amplify"
  value       = aws_amplify_app.frontend.default_domain
}

output "frontend_url" {
  description = "URL HTTPS pública del frontend desplegado en AWS Amplify"
  value       = "https://${aws_amplify_branch.main.branch_name}.${aws_amplify_app.frontend.default_domain}"
}
