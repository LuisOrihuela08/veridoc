output "instance_id" {
  description = "ID de la instancia EC2 (usado por aws ssm send-command en cd.yml)"
  value       = aws_instance.backend.id
}

output "public_dns" {
  description = "DNS público de la instancia EC2 (origen de CloudFront)"
  value       = aws_instance.backend.public_dns
}

output "public_ip" {
  description = "IP pública de la instancia EC2"
  value       = aws_instance.backend.public_ip
}

output "groq_ssm_parameter_name" {
  description = "Nombre del parámetro SSM donde se almacena GROQ_API_KEY"
  value       = aws_ssm_parameter.groq_api_key.name
}
