variable "queue_name" {
  description = "Nombre de la cola principal de procesamiento SQS"
  type        = string
  default     = "veridoc-processing-queue"
}

variable "dlq_name" {
  description = "Nombre de la Dead-Letter Queue (DLQ)"
  type        = string
  default     = "veridoc-dlq"
}

variable "visibility_timeout_seconds" {
  description = "Tiempo de visibilidad SQS (suficiente para Textract + Groq)"
  type        = number
  default     = 180
}

variable "max_receive_count" {
  description = "Intentos máximos antes de mover el mensaje a la DLQ"
  type        = number
  default     = 3
}

variable "tags" {
  description = "Etiquetas comunes para recursos AWS"
  type        = map(string)
  default     = {}
}
