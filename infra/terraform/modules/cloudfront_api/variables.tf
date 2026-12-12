variable "project_name" {
  description = "Prefijo del proyecto"
  type        = string
  default     = "veridoc"
}

variable "ec2_public_dns" {
  description = "DNS público de la instancia EC2 que expone Spring Boot en el puerto 8080"
  type        = string
}

variable "tags" {
  description = "Etiquetas comunes para recursos AWS"
  type        = map(string)
  default     = {}
}
