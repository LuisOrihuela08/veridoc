variable "table_name" {
  description = "Nombre de la tabla DynamoDB para VeriDoc"
  type        = string
  default     = "VeriDocDocuments"
}

variable "tags" {
  description = "Etiquetas comunes para recursos AWS"
  type        = map(string)
  default     = {}
}
