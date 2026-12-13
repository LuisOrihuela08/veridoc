# VeriDoc — Intelligent Document Processing (IDP) Platform

Plataforma empresarial orientada a eventos para procesar automáticamente facturas, boletas y órdenes de compra (PDF de 1 página o imágenes). Combina **Amazon Textract (`AnalyzeExpense`)**, **Spring AI Structured Outputs (`BeanOutputConverter<InvoiceData>` sobre Java 17 Records)**, validación financiera determinista con **`BigDecimal`**, orquestación visual con **AWS Step Functions (`waitForTaskToken`)** y despliegue contenedorizado en **Amazon EC2 + AWS SSM (cero SSH) + CloudFront HTTPS**.

---

## Arquitectura

```mermaid
flowchart LR
    UI["Frontend React + Vite\n(AWS Amplify HTTPS)"] -->|1. POST /upload-url| CF["Amazon CloudFront\n(HTTPS, CachingDisabled)"]
    CF -->|HTTP :8080| EC2["Spring Boot 4 / Java 17\nDocker en EC2 c7i-flex.large\n(SSM sin SSH)"]
    UI -->|2. PUT directo| S3["Amazon S3\n(raw/{id}/{file})"]
    S3 -->|3. Object Created\nprefix: raw/| EB["Amazon EventBridge"]
    EB -->|4. StartExecution| SFN["AWS Step Functions\n(state_machine.asl.json)"]
    SFN -->|5. waitForTaskToken| SQS["Amazon SQS\n+ DLQ"]
    SQS -->|6. @SqsListener| EC2
    EC2 -->|7. OCR| TX["Amazon Textract\nAnalyzeExpense"]
    EC2 -->|8. Structured Output| LLM["Groq Llama 3.3 (prod)\nOllama Llama 3.2 (local)"]
    EC2 -->|9. Validacion BigDecimal\ny persistencia| DDB["Amazon DynamoDB\nVeriDocDocuments"]
    EC2 -->|10. SendTaskSuccess / Failure| SFN
    SFN -->|NEEDS_MANUAL_REVIEW| SNS["Amazon SNS\n(Alerta Human-in-the-Loop)"]
```

---

## Stack Tecnológico

| Capa | Tecnologías |
|---|---|
| **Backend** | Java 17 LTS, Spring Boot 4.2, Spring Cloud AWS 4.2 (`s3`, `sqs`, `dynamodb`), Spring AI 2.1 (`BeanOutputConverter`), AWS SDK v2 (`textract`, `sfn`), Swagger UI (`springdoc-openapi 3.2`) |
| **IA & Validación** | Amazon Textract (`AnalyzeExpense`), Groq API (`llama-3.3-70b-versatile`, `temperature: 0.0`) en `prod`, Ollama (`llama3.2`) en `local`, `BigDecimal` con tolerancia `0.02` |
| **Orquestación & Datos** | Amazon S3 (anti-loop `raw/` y `archive/`), EventBridge, AWS Step Functions (ASL), SQS + DLQ, SNS, DynamoDB |
| **Cómputo & Red AWS** | Amazon ECR, EC2 `c7i-flex.large` (Amazon Linux 2023, EBS `20 GB gp3` cifrado), IAM Instance Profile Least Privilege, AWS SSM (sin SSH puerto 22), SSM Parameter Store (`GROQ_API_KEY`), CloudFront HTTPS |
| **Frontend** | React 19, Vite 6, Tailwind CSS v4 (consola oscura negro/verde), carga por lotes, visor lado a lado, aprobación manual, exportación CSV (Excel) y JSON, AWS Amplify Hosting |
| **DevOps & Local** | Docker Compose (LocalStack + Ollama), Terraform modular, GitHub Actions (`ci.yml` + `cd.yml` unificado `deploy` / `destroy`) |

---

## Ejecución Local (100% Offline con LocalStack + Ollama)

### 1. Variables de entorno y contenedores
```bash
cp .env.example .env
# (Opcional) Pega tu LOCALSTACK_AUTH_TOKEN en .env
docker compose up -d
docker exec -it veridoc-ollama ollama pull llama3.2
```
Al iniciar, `localstack-init/init-aws.sh` crea automáticamente el bucket S3 con CORS, las colas SQS + DLQ y la tabla DynamoDB `VeriDocDocuments`.

### 2. Backend (Spring Boot)
```bash
cd backend
./mvnw spring-boot:run
```
- Swagger UI: http://localhost:8080/swagger-ui.html
- Health check: http://localhost:8080/actuator/health
- Ejecutar tests unitarios:
  ```bash
  ./mvnw test "-Dtest=ValidationServiceTest,StructuringServiceTest,DocumentControllerTest,TextractServiceTest,StepFunctionsCallbackServiceTest,DocumentProcessingListenerTest"
  ```

### 3. Frontend (React + Vite)
```bash
cd frontend
npm install
npm run dev
```
Abre http://localhost:5173 y arrastra las facturas de prueba de `sample-invoices/` (`factura-acme.png` para `VALIDATED` y `factura-discrepancy.png` para `NEEDS_MANUAL_REVIEW`).

Para disparar el `@SqsListener` manualmente en local (sin Step Functions):
```bash
docker exec -it veridoc-localstack awslocal sqs send-message \
  --queue-url http://localhost:4566/000000000000/veridoc-processing-queue \
  --message-body '{"taskToken":"local-token","documentId":"<DOCUMENT_ID>","bucket":"veridoc-documents-local","key":"<RAW_S3_KEY>"}'
```

---

## Despliegue en AWS (GitHub Actions `cd.yml`)

Configura los siguientes **Secrets** y **Variables** en tu repositorio de GitHub (`Settings → Secrets and variables → Actions`):

| Tipo | Nombre | Descripción |
|---|---|---|
| Secret | `AWS_ACCESS_KEY_ID` | Credencial IAM para Terraform, ECR, Amplify y SSM |
| Secret | `AWS_SECRET_ACCESS_KEY` | Secreto IAM correspondiente |
| Secret | `GROQ_API_KEY` | API Key gratuita de Groq (se guarda en AWS SSM Parameter Store `SecureString`) |
| Secret | `ALERT_EMAIL` | *(Opcional)* Correo para alertas SNS de revisión manual |
| Variable | `AWS_REGION` | *(Opcional)* Región AWS (por defecto `us-east-1`) |

### Cómo desplegar o destruir (100% automatizado, sin tokens extra)
1. Ve a la pestaña **Actions → VeriDoc CD (Deploy / Destroy) → Run workflow**.
2. Selecciona **`deploy`**: Terraform crea **todo** (DynamoDB, SQS/DLQ, SNS, S3, EventBridge, Step Functions, ECR, EC2, CloudFront HTTPS y **AWS Amplify**), despliega el backend en EC2 vía AWS SSM, compila el frontend con `VITE_API_BASE_URL` apuntando a CloudFront y sube el ZIP directamente a Amplify.
3. Abre el **Summary** del workflow para obtener las URLs HTTPS de **Amplify (Frontend)** y **CloudFront (API)**.
4. Cuando quieras apagar el entorno para evitar costos, ejecuta el mismo workflow eligiendo **`destroy`**.
