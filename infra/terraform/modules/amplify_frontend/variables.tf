variable "project_name" {
  description = "Prefijo del proyecto"
  type        = string
  default     = "veridoc"
}

variable "branch_name" {
  description = "Nombre de la rama en AWS Amplify"
  type        = string
  default     = "main"
}

variable "tags" {
  description = "Etiquetas comunes para recursos AWS"
  type        = map(string)
  default     = {}
}
