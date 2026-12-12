variable "topic_name" {
  description = "Nombre del tópico SNS para alertas de revisión manual"
  type        = string
  default     = "veridoc-manual-review-alerts"
}

variable "alert_email" {
  description = "Correo opcional para suscribir a las alertas SNS (vacío para omitir)"
  type        = string
  default     = ""
}

variable "tags" {
  description = "Etiquetas comunes para recursos AWS"
  type        = map(string)
  default     = {}
}
