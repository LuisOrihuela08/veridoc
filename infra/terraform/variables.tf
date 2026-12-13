variable "project_name" {
  description = "Prefijo del proyecto para nombrar recursos AWS"
  type        = string
  default     = "veridoc"
}

variable "environment" {
  description = "Entorno de despliegue (ej. prod)"
  type        = string
  default     = "prod"
}

variable "aws_region" {
  description = "Región AWS de despliegue"
  type        = string
  default     = "us-east-1"
}

variable "instance_type" {
  description = "Tipo de instancia EC2 para el contenedor Spring Boot"
  type        = string
  default     = "c7i-flex.large"
}

variable "dynamodb_table_name" {
  description = "Nombre de la tabla DynamoDB"
  type        = string
  default     = "VeriDocDocuments"
}

variable "groq_api_key" {
  description = "API Key de Groq (pasar vía TF_VAR_groq_api_key o terraform.tfvars, nunca commitear)"
  type        = string
  sensitive   = true
}

variable "alert_email" {
  description = "Correo opcional para recibir alertas SNS de documentos en NEEDS_MANUAL_REVIEW"
  type        = string
  default     = ""
}

variable "cors_allowed_origins" {
  description = "Orígenes permitidos por CORS (soporta wildcard https://*.amplifyapp.com en S3 y Spring Boot)"
  type        = list(string)
  default     = ["https://*.amplifyapp.com", "http://localhost:5173"]
}

variable "amplify_branch_name" {
  description = "Nombre de la rama a desplegar en AWS Amplify"
  type        = string
  default     = "main"
}
