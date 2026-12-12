output "state_machine_arn" {
  description = "ARN de la máquina de estados Step Functions"
  value       = aws_sfn_state_machine.veridoc.arn
}

output "state_machine_name" {
  description = "Nombre de la máquina de estados Step Functions"
  value       = aws_sfn_state_machine.veridoc.name
}

output "eventbridge_rule_arn" {
  description = "ARN de la regla EventBridge filtrada a raw/"
  value       = aws_cloudwatch_event_rule.s3_raw_upload.arn
}
