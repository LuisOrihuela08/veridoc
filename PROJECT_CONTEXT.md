# PROJECT_CONTEXT.md: VeriDoc - Intelligent Document Processing (IDP) Platform

## 1. Visión General del Proyecto
VeriDoc es una plataforma empresarial orientada a eventos para procesar automáticamente facturas, boletas y órdenes de compra (PDF de 1 página o imágenes). Combina OCR nativo mediante Amazon Textract (`AnalyzeExpense`) con extracción estructurada tipada usando Spring AI (`BeanOutputConverter` + Java Records) sobre Groq API (cloud, $0) u Ollama (local), validación financiera con `BigDecimal`, orquestación visual distribuida con AWS Step Functions y despliegue del backend contenedorizado en Amazon EC2 + SSM (sin SSH) + CloudFront (HTTPS).

## 2. Objetivo Principal
Construir una arquitectura distribuida, resiliente y tipada en Java 17 que demuestre:
- Spring AI Structured Outputs (`BeanOutputConverter<InvoiceData>`) mapeando salidas de LLM a Java Records estrictos.
- Orquestación multi-paso con AWS Step Functions (ASL) usando el patrón empresarial `sqs:sendMessage.waitForTaskToken` hacia Spring Boot en Amazon EC2.
- Despliegue IaaS moderno en AWS: Amazon EC2 (`c7i-flex.large` — 2 vCPU, 4 GB RAM, EBS `20 GB gp3` cifrado, Amazon Linux 2023) corriendo Docker desde Amazon ECR, con IAM Instance Profile, despliegue vía AWS SSM Send-Command (sin puerto SSH 22 abierto) y Amazon CloudFront delante para HTTPS automático.
- Procesamiento híbrido de IA: Amazon Textract (OCR de facturas/tablas) + Groq/Llama 3.3 (normalización semántica y estructuración), sin AWS Bedrock ni APIs de pago.
- Resiliencia con SQS Dead-Letter Queues (DLQ), reintentos exponenciales y alertas Human-in-the-Loop con Amazon SNS.
- Desarrollo local offline con LocalStack + Ollama, frontend en React alojado en AWS Amplify y CI/CD con `ci.yml` y `cd.yml` unificado (`deploy` / `destroy`).

## 3. Stack Tecnológico Estricto
- **Lenguaje & Backend:** Java 17 LTS, Spring Boot 3.3.x+, Spring Cloud AWS (`spring-cloud-aws-starter-sqs`, `spring-cloud-aws-starter-dynamodb`), Spring AI (`spring-ai-openai` para Groq en `prod` y Ollama en `local`, usando `BeanOutputConverter`).
- **Servicios de IA:**
  - Amazon Textract nativo (`AnalyzeExpense` síncrono — acepta `.png`, `.jpg`, `.jpeg` y PDF de 1 página hasta 10 MB).
  - Groq API (`llama-3.3-70b-versatile`, `base-url: https://api.groq.com/openai`, temperatura `0.0`) en `prod` / Ollama (`llama3.2`) en `local`.
- **Cómputo y Red AWS:**
  - Amazon EC2 (`c7i-flex.large` — 2 vCPU, 4 GB RAM, `root_block_device` de `20 GB` tipo `gp3` con `encrypted = true`, Amazon Linux 2023) con `user_data` para instalar Docker, autenticar contra ECR y ejecutar el contenedor Spring Boot.
  - Amazon ECR (repositorio para la imagen Docker multi-stage de Java 17).
  - AWS Systems Manager (SSM): `AmazonSSMManagedInstanceCore` para gestión y despliegues vía `ssm send-command` sin abrir SSH (puerto 22), + SSM Parameter Store para `GROQ_API_KEY`.
  - Amazon CloudFront: distribución HTTPS delante de `EC2:8080` usando `CachingDisabled` y `AllViewerExceptHostHeader` (permitiendo `GET, HEAD, OPTIONS, PUT, POST, PATCH, DELETE`).
- **Base de Datos NoSQL:** Amazon DynamoDB (Tabla `VeriDocDocuments`).
- **Servicios AWS Nativos:**
  - Amazon S3 (bucket con EventBridge habilitado, prefijos `raw/` y `archive/`, CORS para `PUT`).
  - Amazon EventBridge (regla filtrada exclusivamente a `prefix: "raw/"` para disparar Step Functions).
  - AWS Step Functions (definición ASL en archivo separado `state_machine.asl.json`).
  - Amazon SQS (cola principal `veridoc-processing-queue` + Dead-Letter Queue `veridoc-dlq`).
  - Amazon SNS (tópico de alertas para documentos en `NEEDS_MANUAL_REVIEW`).
- **Frontend / Cliente:** React (Vite + Tailwind CSS) alojado en AWS Amplify Hosting.
- **Testing & DevOps:** LocalStack (S3, SQS, DynamoDB), Testcontainers, Terraform modular y GitHub Actions (`ci.yml` y `cd.yml` unificado con selector `deploy` / `destroy`).

## 4. Arquitectura y Flujo con Step Functions (`waitForTaskToken`)
1. El frontend (Amplify HTTPS) solicita `POST /api/documents/upload-url` a través de CloudFront → EC2 (Spring Boot) crea registro `PENDING` en DynamoDB y retorna `{ documentId, uploadUrl, s3Key }` apuntando a `raw/{documentId}/{fileName}`.
2. El navegador sube la factura directo a S3 mediante `PUT`.
3. S3 emite evento a EventBridge (filtrado solo por `prefix: "raw/"`) → inicia ejecución en AWS Step Functions pasando `bucket`, `key` y `documentId`.
4. **Máquina de Estados Step Functions (`state_machine.asl.json`):**
   - `MarkProcessing`: Actualiza el ítem en DynamoDB a `status = "PROCESSING"` y guarda `executionArn`.
   - `ProcessDocumentViaSQS`: Envía mensaje a SQS con `arn:aws:states:::sqs:sendMessage.waitForTaskToken` (`{ taskToken, documentId, bucket, key }`).
   - **Worker Spring Boot en EC2 (`@SqsListener`):**
     1. Lee metadata y ejecuta `TextractService` (`AnalyzeExpense`) sobre el objeto S3.
     2. Envía el texto y campos extraídos a `StructuringService` (Spring AI + `BeanOutputConverter<InvoiceData>`).
     3. Ejecuta `ValidationService` con `BigDecimal`.
     4. Guarda `invoiceData` y `discrepancies` en DynamoDB.
     5. Llama a `SfnClient.sendTaskSuccess(taskToken, resultJson)` (o `sendTaskFailure` ante error).
   - `CheckValidation` (`Choice`):
     - Si `$.validationStatus == "VALIDATED"`: marca `status = "VALIDATED"` en DynamoDB (y opcionalmente copia el objeto a `archive/{documentId}/{fileName}`).
     - Si `$.validationStatus == "NEEDS_MANUAL_REVIEW"`: publica alerta en Amazon SNS y marca `status = "NEEDS_MANUAL_REVIEW"` en DynamoDB.
   - `Catch` global: marca `status = "FAILED"` con `errorMessage` en DynamoDB y envía detalle a la DLQ.

## 5. Reglas de Negocio, Modelo de Datos y Contratos

### 5.1 Reglas de Validación Financiera (`BigDecimal`)
- Usar siempre `BigDecimal` con tolerancia de redondeo `TOLERANCE = new BigDecimal("0.02")`.
- Validar:
  1. `supplierName` e `invoiceNumber` no nulos ni vacíos.
  2. `totalAmount` mayor a `0`.
  3. Si `items` no está vacío: `abs(sum(item.quantity * item.unitPrice) - subtotal) <= 0.02`.
  4. `abs((subtotal + taxAmount) - totalAmount) <= 0.02`.
- Si todas pasan → `validationStatus = "VALIDATED"`, `discrepancies = []`.
- Si falla alguna → `validationStatus = "NEEDS_MANUAL_REVIEW"`, agregando mensajes descriptivos en `discrepancies`.

### 5.2 Esquema de DynamoDB (`VeriDocDocuments`)
- **Clave Primaria:** `documentId` (Partition Key, String UUID).
- **Atributos:** `fileName`, `contentType`, `rawS3Key`, `archiveS3Key`, `status` (`"PENDING"` | `"PROCESSING"` | `"VALIDATED"` | `"NEEDS_MANUAL_REVIEW"` | `"FAILED"`), `executionArn`, `invoiceData` (mapa: `invoiceNumber`, `issueDate`, `currency`, `supplierName`, `supplierTaxId`, `items` lista de `{ description, quantity, unitPrice, lineTotal }`, `subtotal`, `taxAmount`, `totalAmount`), `discrepancies` (lista de strings), `errorMessage`, `createdAt`, `updatedAt`.

### 5.3 Contrato de Endpoints REST (Spring Boot + Swagger UI)
- `POST /api/documents/upload-url`: Recibe `{ fileName, contentType }`. Valida extensiones (`.pdf`, `.png`, `.jpg`, `.jpeg`), crea ítem `PENDING` en DynamoDB y devuelve `{ documentId, uploadUrl, s3Key }`.
- `GET /api/documents`: Lista documentos ordenados por `createdAt` desc (filtro opcional `?status=...`).
- `GET /api/documents/{documentId}`: Devuelve el documento completo + `previewUrl` (Pre-signed `GET` URL de S3 válida por 15 minutos).
- `PATCH /api/documents/{documentId}/approve`: Permite aprobar manualmente un documento en `NEEDS_MANUAL_REVIEW` cambiándolo a `VALIDATED`.
- `DELETE /api/documents/{documentId}`: Elimina el objeto en S3 y el registro en DynamoDB.
- `GET /actuator/health`: Health check del servicio en EC2.

### 5.4 Convención Anti-Loop en S3
- Subidas: `raw/{documentId}/{fileName}` (único prefijo escuchado por EventBridge).
- Archivados: `archive/{documentId}/{fileName}` (fuera de `raw/` para evitar invocaciones recursivas).

## 6. Estructura del Repositorio (Monorepo)
~~~text
veridoc-idp/
├── backend/
│   ├── src/main/java/com/portfolio/veridoc/
│   │   ├── domain/ (InvoiceData.java, LineItem.java, DocumentRecord.java)
│   │   ├── controller/ (DocumentController.java)
│   │   ├── service/ (TextractService.java, StructuringService.java, ValidationService.java, S3Service.java)
│   │   ├── listener/ (DocumentProcessingListener.java)
│   │   └── config/ (SpringAiConfig.java, AwsConfig.java)
│   ├── src/test/
│   ├── Dockerfile (Multi-stage Java 17)
│   └── pom.xml / build.gradle
├── frontend/
│   ├── src/ (DocumentUploader, SplitViewer, InvoiceDetailsForm, StatusBadge)
│   ├── package.json
│   └── amplify.yml
├── infra/
│   └── terraform/
│       ├── modules/
│       │   ├── ecr/
│       │   ├── ec2_docker/ (EC2 + user_data + IAM Instance Profile + SG sin SSH)
│       │   ├── cloudfront_api/ (HTTPS proxy sin caché hacia EC2:8080)
│       │   ├── s3_eventbridge/
│       │   ├── sqs_dlq/
│       │   ├── sns/
│       │   ├── dynamodb/
│       │   └── step_functions/ (state_machine.asl.json)
│       ├── main.tf
│       ├── variables.tf
│       └── outputs.tf
├── .github/workflows/
│   ├── ci.yml
│   └── cd.yml (workflow_dispatch con selector deploy / destroy)
├── docker-compose.yml (LocalStack + Ollama)
└── README.md
~~~

## 7. Fases de Implementación para el Agente
- **Fase 1 (Local & Core):** Configurar `docker-compose.yml` (LocalStack + Ollama), crear Java Records (`InvoiceData`, `LineItem`), `BeanOutputConverter`, `ValidationService` (`BigDecimal`) con tests unitarios y endpoints REST con Swagger UI.
- **Fase 2 (Textract, SQS & Callbacks):** Implementar `TextractService` (`AnalyzeExpense`, con stub/mock en perfil `local` para poder probar offline con LocalStack) y `DocumentProcessingListener` (`@SqsListener`) con callback `SendTaskSuccess`/`SendTaskFailure` en perfil `prod`.
- **Fase 3 (Terraform: EC2 + CloudFront + Step Functions):** Escribir `state_machine.asl.json` y los módulos Terraform (`ecr`, `ec2_docker`, `cloudfront_api`, `s3_eventbridge`, `sqs_dlq`, `sns`, `dynamodb`, `step_functions`) aplicando IAM Least Privilege y sin abrir SSH (puerto 22).
- **Fase 4 (Frontend & CI/CD):** Crear la SPA en `frontend/` (React + Vite + Tailwind, visor lado a lado, polling ligero, botón de aprobación manual) y configurar `ci.yml` + `cd.yml` unificado (`workflow_dispatch` con selector `deploy` | `destroy`, desplegando actualizaciones en EC2 vía AWS SSM Send-Command).

## 8. Reglas de Desarrollo para la IA
- NO usar ECS Fargate ni ALB; desplegar el contenedor Docker de Spring Boot en **Amazon EC2 (`c7i-flex.large`, 2 vCPU, 4 GB RAM, volumen raíz `20 GB gp3` cifrado)** con `IAM Instance Profile`, sin abrir el puerto 22 (SSH) y gestionado vía **AWS SSM**.
- Configurar **Amazon CloudFront** delante de `EC2:8080` con caché desactivada (`CachingDisabled`) y todos los métodos HTTP habilitados para proveer HTTPS al frontend en Amplify.
- Usar siempre Java 17 Records para DTOs y salidas estructuradas de Spring AI (`BeanOutputConverter<InvoiceData>`), con temperatura `0.0` para JSON determinístico.
- Usar exclusivamente `BigDecimal` para todos los cálculos monetarios (nunca `double` ni `float`).
- Mantener la definición de Step Functions en `state_machine.asl.json` independiente e inyectar ARNs vía `templatefile()` en Terraform.
- Soportar perfil `local` (LocalStack + Ollama + mock de Textract/StepFunctions) y perfil `prod` (AWS real + Groq API) sin cambiar lógica de negocio.
- Unificar despliegue y destrucción en un solo archivo `.github/workflows/cd.yml` usando `on.workflow_dispatch.inputs.action` (`type: choice`, opciones `["deploy", "destroy"]`) en lugar de separar `deploy.yml` y `destroy.yml`.
- Nunca hardcodear credenciales ni `GROQ_API_KEY`; usar variables de entorno en local y SSM Parameter Store + IAM Instance Profile en EC2.