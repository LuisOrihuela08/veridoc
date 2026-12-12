variable "repository_name" {
  description = "Nombre del repositorio Amazon ECR para el backend Spring Boot"
  type        = string
  default     = "veridoc-backend"
}

variable "force_delete" {
  description = "Permite destruir el repositorio ECR aunque contenga imágenes"
  type        = bool
  default     = true
}

variable "tags" {
  description = "Etiquetas comunes para recursos AWS"
  type        = map(string)
  default     = {}
}
