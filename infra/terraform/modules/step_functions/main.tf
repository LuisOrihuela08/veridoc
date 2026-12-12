# ==============================================================================
# IAM Role (Least Privilege) para AWS Step Functions
# ==============================================================================
resource "aws_iam_role" "sfn_role" {
  name = "${var.project_name}-sfn-role"

  assume_role_policy = jsonencode({
    Version = "2012-10-17"
    Statement = [
      {
        Effect    = "Allow"
        Principal = { Service = "states.amazonaws.com" }
        Action    = "sts:AssumeRole"
      }
    ]
  })

  tags = var.tags
}

resource "aws_iam_role_policy" "sfn_policy" {
  name = "${var.project_name}-sfn-least-privilege"
  role = aws_iam_role.sfn_role.id

  policy = jsonencode({
    Version = "2012-10-17"
    Statement = [
      {
        Sid      = "DynamoDBUpdateStatus"
        Effect   = "Allow"
        Action   = ["dynamodb:UpdateItem"]
        Resource = var.dynamodb_table_arn
      },
      {
        Sid      = "SQSSendProcessingAndDLQ"
        Effect   = "Allow"
        Action   = ["sqs:SendMessage"]
        Resource = [var.sqs_queue_arn, var.sqs_dlq_arn]
      },
      {
        Sid      = "SNSPublishManualReview"
        Effect   = "Allow"
        Action   = ["sns:Publish"]
        Resource = var.sns_topic_arn
      }
    ]
  })
}

# ==============================================================================
# Máquina de Estados Step Functions (ASL inyectada con templatefile)
# ==============================================================================
resource "aws_sfn_state_machine" "veridoc" {
  name     = "${var.project_name}-processing-workflow"
  role_arn = aws_iam_role.sfn_role.arn

  definition = templatefile("${path.module}/state_machine.asl.json", {
    dynamodb_table_name = var.dynamodb_table_name
    sqs_queue_url       = var.sqs_queue_url
    sqs_dlq_url         = var.sqs_dlq_url
    sns_topic_arn       = var.sns_topic_arn
  })

  tags = merge(var.tags, {
    Name = "${var.project_name}-processing-workflow"
  })
}

# ==============================================================================
# EventBridge: dispara Step Functions SOLO para objetos creados bajo prefix "raw/"
# ==============================================================================
resource "aws_iam_role" "eventbridge_sfn_role" {
  name = "${var.project_name}-eventbridge-sfn-role"

  assume_role_policy = jsonencode({
    Version = "2012-10-17"
    Statement = [
      {
        Effect    = "Allow"
        Principal = { Service = "events.amazonaws.com" }
        Action    = "sts:AssumeRole"
      }
    ]
  })

  tags = var.tags
}

resource "aws_iam_role_policy" "eventbridge_sfn_policy" {
  name = "${var.project_name}-eventbridge-start-sfn"
  role = aws_iam_role.eventbridge_sfn_role.id

  policy = jsonencode({
    Version = "2012-10-17"
    Statement = [
      {
        Sid      = "StartVeriDocStateMachine"
        Effect   = "Allow"
        Action   = ["states:StartExecution"]
        Resource = aws_sfn_state_machine.veridoc.arn
      }
    ]
  })
}

resource "aws_cloudwatch_event_rule" "s3_raw_upload" {
  name        = "${var.project_name}-s3-raw-upload-rule"
  description = "Dispara Step Functions solo cuando se sube un documento en el prefijo raw/ (convencion anti-loop)"

  event_pattern = jsonencode({
    source      = ["aws.s3"]
    detail-type = ["Object Created"]
    detail = {
      bucket = {
        name = [var.s3_bucket_name]
      }
      object = {
        key = [{ prefix = "raw/" }]
      }
    }
  })

  tags = var.tags
}

resource "aws_cloudwatch_event_target" "start_sfn" {
  rule      = aws_cloudwatch_event_rule.s3_raw_upload.name
  target_id = "VeriDocStepFunctionsTarget"
  arn       = aws_sfn_state_machine.veridoc.arn
  role_arn  = aws_iam_role.eventbridge_sfn_role.arn

  input_transformer {
    input_paths = {
      bucket = "$.detail.bucket.name"
      key    = "$.detail.object.key"
    }
    input_template = <<EOF
{"bucket": <bucket>, "key": <key>}
EOF
  }
}
