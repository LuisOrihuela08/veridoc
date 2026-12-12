#!/bin/bash
set -e

echo "=== Inicializando recursos AWS en LocalStack para VeriDoc ==="

# 1. Bucket S3 + CORS para subidas directas (PUT) desde el navegador
awslocal s3 mb s3://veridoc-documents-local
awslocal s3api put-bucket-cors --bucket veridoc-documents-local --cors-configuration '{
  "CORSRules": [
    {
      "AllowedHeaders": ["*"],
      "AllowedMethods": ["GET", "PUT", "POST", "DELETE", "HEAD"],
      "AllowedOrigins": ["http://localhost:5173", "http://localhost:3000"],
      "ExposeHeaders": ["ETag"],
      "MaxAgeSeconds": 3000
    }
  ]
}'

# 2. Colas SQS: Dead-Letter Queue (DLQ) + Cola principal con RedrivePolicy
awslocal sqs create-queue --queue-name veridoc-dlq
DLQ_ARN=$(awslocal sqs get-queue-attributes \
  --queue-url http://localhost:4566/000000000000/veridoc-dlq \
  --attribute-names QueueArn \
  --query 'Attributes.QueueArn' \
  --output text)

awslocal sqs create-queue \
  --queue-name veridoc-processing-queue \
  --attributes "{\"RedrivePolicy\":\"{\\\"deadLetterTargetArn\\\":\\\"${DLQ_ARN}\\\",\\\"maxReceiveCount\\\":\\\"3\\\"}\"}"

# 3. Tabla DynamoDB: VeriDocDocuments (PK: documentId)
awslocal dynamodb create-table \
  --table-name VeriDocDocuments \
  --attribute-definitions AttributeName=documentId,AttributeType=S \
  --key-schema AttributeName=documentId,KeyType=HASH \
  --billing-mode PAY_PER_REQUEST

echo "=== Recursos LocalStack listos ==="
