variable "bucket_name" {
  description = "Nombre globalmente único del bucket S3 de VeriDoc"
  type        = string
}

variable "cors_allowed_origins" {
  description = "Orígenes permitidos para subidas directas PUT desde el navegador (Amplify / localhost)"
  type        = list(string)
  default     = ["*"]
}

variable "force_destroy" {
  description = "Permite vaciar y destruir el bucket automáticamente en terraform destroy"
  type        = bool
  default     = true
}

variable "tags" {
  description = "Etiquetas comunes para recursos AWS"
  type        = map(string)
  default     = {}
}
