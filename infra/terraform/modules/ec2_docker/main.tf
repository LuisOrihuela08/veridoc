# AMI oficial mas reciente de Amazon Linux 2023 (x86_64)
data "aws_ssm_parameter" "al2023_ami" {
  name = "/aws/service/ami-amazon-linux-latest/al2023-ami-kernel-default-x86_64"
}

# Prefix List oficial de AWS CloudFront (para restringir el puerto 8080 solo a trafico desde CloudFront)
data "aws_ec2_managed_prefix_list" "cloudfront" {
  name = "com.amazonaws.global.cloudfront.origin-facing"
}

# VPC por defecto de la region
data "aws_vpc" "default" {
  default = true
}

# ==============================================================================
# SSM Parameter Store para GROQ_API_KEY (cifrado SecureString, nunca en texto plano)
# ==============================================================================
resource "aws_ssm_parameter" "groq_api_key" {
  name        = "/${var.project_name}/prod/groq-api-key"
  description = "API Key de Groq para Spring AI en VeriDoc"
  type        = "SecureString"
  value       = var.groq_api_key
  overwrite   = true

  tags = var.tags
}

# ==============================================================================
# Security Group SIN puerto SSH (22) abierto - solo 8080 desde CloudFront
# ==============================================================================
resource "aws_security_group" "ec2_backend" {
  name        = "${var.project_name}-ec2-backend-sg"
  description = "Permite trafico HTTP 8080 solo desde CloudFront. Sin acceso SSH (gestion via SSM)."
  vpc_id      = data.aws_vpc.default.id

  ingress {
    description     = "Spring Boot HTTP 8080 exclusivamente desde CloudFront"
    from_port       = 8080
    to_port         = 8080
    protocol        = "tcp"
    prefix_list_ids = [data.aws_ec2_managed_prefix_list.cloudfront.id]
  }

  egress {
    description = "Salida a AWS APIs (ECR, S3, SQS, DynamoDB, Textract, SFN, SSM) y Groq API"
    from_port   = 0
    to_port     = 0
    protocol    = "-1"
    cidr_blocks = ["0.0.0.0/0"]
  }

  tags = merge(var.tags, {
    Name = "${var.project_name}-ec2-backend-sg"
  })
}

# ==============================================================================
# IAM Role & Instance Profile (Least Privilege + SSM sin SSH)
# ==============================================================================
resource "aws_iam_role" "ec2_role" {
  name = "${var.project_name}-ec2-backend-role"

  assume_role_policy = jsonencode({
    Version = "2012-10-17"
    Statement = [
      {
        Effect    = "Allow"
        Principal = { Service = "ec2.amazonaws.com" }
        Action    = "sts:AssumeRole"
      }
    ]
  })

  tags = var.tags
}

# Habilita AWS Systems Manager (Session Manager + ssm send-command) sin abrir SSH
resource "aws_iam_role_policy_attachment" "ssm_core" {
  role       = aws_iam_role.ec2_role.name
  policy_arn = "arn:aws:iam::aws:policy/AmazonSSMManagedInstanceCore"
}

resource "aws_iam_role_policy" "ec2_least_privilege" {
  name = "${var.project_name}-ec2-least-privilege"
  role = aws_iam_role.ec2_role.id

  policy = jsonencode({
    Version = "2012-10-17"
    Statement = [
      {
        Sid      = "ECRAuthToken"
        Effect   = "Allow"
        Action   = ["ecr:GetAuthorizationToken"]
        Resource = "*"
      },
      {
        Sid    = "ECRPullBackendImage"
        Effect = "Allow"
        Action = [
          "ecr:BatchCheckLayerAvailability",
          "ecr:GetDownloadUrlForLayer",
          "ecr:BatchGetImage"
        ]
        Resource = var.ecr_repository_arn
      },
      {
        Sid    = "S3DocumentsAccess"
        Effect = "Allow"
        Action = [
          "s3:GetObject",
          "s3:PutObject",
          "s3:DeleteObject",
          "s3:ListBucket"
        ]
        Resource = [
          var.s3_bucket_arn,
          "${var.s3_bucket_arn}/*"
        ]
      },
      {
        Sid    = "DynamoDBDocumentsCRUD"
        Effect = "Allow"
        Action = [
          "dynamodb:GetItem",
          "dynamodb:PutItem",
          "dynamodb:UpdateItem",
          "dynamodb:DeleteItem",
          "dynamodb:Scan",
          "dynamodb:Query"
        ]
        Resource = var.dynamodb_table_arn
      },
      {
        Sid    = "SQSConsumeProcessingQueue"
        Effect = "Allow"
        Action = [
          "sqs:ReceiveMessage",
          "sqs:DeleteMessage",
          "sqs:GetQueueAttributes",
          "sqs:GetQueueUrl",
          "sqs:ChangeMessageVisibility"
        ]
        Resource = var.sqs_queue_arn
      },
      {
        Sid    = "TextractAnalyzeExpense"
        Effect = "Allow"
        Action = ["textract:AnalyzeExpense"]
        # AnalyzeExpense no soporta restricciones a nivel de ARN de recurso en IAM
        Resource = "*"
      },
      {
        Sid    = "StepFunctionsTaskCallbacks"
        Effect = "Allow"
        Action = [
          "states:SendTaskSuccess",
          "states:SendTaskFailure"
        ]
        # SendTaskSuccess/SendTaskFailure operan por taskToken y requieren Resource: "*" en IAM
        Resource = "*"
      },
      {
        Sid      = "SSMReadGroqApiKey"
        Effect   = "Allow"
        Action   = ["ssm:GetParameter"]
        Resource = aws_ssm_parameter.groq_api_key.arn
      }
    ]
  })
}

resource "aws_iam_instance_profile" "ec2_profile" {
  name = "${var.project_name}-ec2-backend-profile"
  role = aws_iam_role.ec2_role.name
}

# ==============================================================================
# Instancia Amazon EC2 (c7i-flex.large, 20 GB gp3 cifrado, Amazon Linux 2023)
# ==============================================================================
resource "aws_instance" "backend" {
  ami                         = data.aws_ssm_parameter.al2023_ami.value
  instance_type               = var.instance_type
  iam_instance_profile        = aws_iam_instance_profile.ec2_profile.name
  vpc_security_group_ids      = [aws_security_group.ec2_backend.id]
  associate_public_ip_address = true

  root_block_device {
    volume_size = 20
    volume_type = "gp3"
    encrypted   = true
  }

  metadata_options {
    http_endpoint = "enabled"
    http_tokens   = "required" # IMDSv2 obligatorio
  }

  user_data = templatefile("${path.module}/user_data.sh.tftpl", {
    aws_region            = var.aws_region
    ecr_repository_url    = var.ecr_repository_url
    s3_bucket_name        = var.s3_bucket_name
    sqs_queue_name        = var.sqs_queue_name
    dynamodb_table_name   = var.dynamodb_table_name
    cors_allowed_origins  = join(",", var.cors_allowed_origins)
    groq_ssm_param_name   = aws_ssm_parameter.groq_api_key.name
  })

  user_data_replace_on_change = false

  tags = merge(var.tags, {
    Name = "${var.project_name}-backend-ec2"
  })
}
