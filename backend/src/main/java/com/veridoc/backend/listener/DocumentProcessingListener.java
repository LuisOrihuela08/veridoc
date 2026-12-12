package com.veridoc.backend.listener;

import com.veridoc.backend.domain.DocumentRecord;
import com.veridoc.backend.domain.DocumentStatus;
import com.veridoc.backend.domain.InvoiceData;
import com.veridoc.backend.domain.ValidationResult;
import com.veridoc.backend.dto.DocumentProcessingMessage;
import com.veridoc.backend.exception.DocumentNotFoundException;
import com.veridoc.backend.repository.DocumentRepository;
import com.veridoc.backend.service.StepFunctionsCallbackService;
import com.veridoc.backend.service.StructuringService;
import com.veridoc.backend.service.TextractService;
import com.veridoc.backend.service.ValidationService;
import io.awspring.cloud.sqs.annotation.SqsListener;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Instant;

@Slf4j
@Component
@RequiredArgsConstructor
public class DocumentProcessingListener {

    private final DocumentRepository documentRepository;
    private final TextractService textractService;
    private final StructuringService structuringService;
    private final ValidationService validationService;
    private final StepFunctionsCallbackService callbackService;

    @SqsListener("${veridoc.sqs.processing-queue}")
    public void processDocument(DocumentProcessingMessage message) {
        log.info("Mensaje SQS recibido para documentId={}, bucket={}, key={}",
                message.documentId(), message.bucket(), message.key());

        DocumentRecord record = null;
        try {
            record = documentRepository.findById(message.documentId())
                    .orElseThrow(() -> new DocumentNotFoundException(message.documentId()));

            // 1. Marcar como PROCESSING (en local sin Step Functions garantiza la transición)
            record.setStatus(DocumentStatus.PROCESSING);
            record.setUpdatedAt(Instant.now());
            documentRepository.save(record);

            // 2. OCR con Amazon Textract (AnalyzeExpense real en prod / mock en local)
            String rawOcrText = textractService.extractExpenseText(message.bucket(), message.key());

            // 3. Estructuración semántica tipada con Spring AI (BeanOutputConverter<InvoiceData>)
            InvoiceData invoiceData = structuringService.structure(rawOcrText);

            // 4. Validación financiera estricta con BigDecimal (tolerancia 0.02)
            ValidationResult validationResult = validationService.validate(invoiceData);

            // 5. Persistir resultados en DynamoDB
            record.setInvoiceData(DocumentRecord.InvoiceDataBean.fromRecord(invoiceData));
            record.setDiscrepancies(validationResult.discrepancies());
            record.setStatus(validationResult.status());
            record.setErrorMessage(null);
            record.setUpdatedAt(Instant.now());
            documentRepository.save(record);

            // 6. Notificar a AWS Step Functions (waitForTaskToken)
            callbackService.sendSuccess(message.taskToken(), message.documentId(), validationResult);

            log.info("Procesamiento finalizado para documentId={} con status={}",
                    message.documentId(), validationResult.status());
        } catch (Exception ex) {
            log.error("Error procesando documentId={}: {}", message.documentId(), ex.getMessage(), ex);
            markDocumentAsFailed(record, ex.getMessage());
            notifyFailureSafely(message.taskToken(), ex);
            // Relanzar para que SQS gestione reintentos y eventualmente envíe el mensaje a la DLQ
            throw ex;
        }
    }

    private void markDocumentAsFailed(DocumentRecord record, String errorMessage) {
        if (record == null) {
            return;
        }
        try {
            record.setStatus(DocumentStatus.FAILED);
            record.setErrorMessage(errorMessage);
            record.setUpdatedAt(Instant.now());
            documentRepository.save(record);
        } catch (Exception dbEx) {
            log.error("No se pudo actualizar estado FAILED en DynamoDB para documentId={}", record.getDocumentId(), dbEx);
        }
    }

    private void notifyFailureSafely(String taskToken, Exception originalEx) {
        try {
            callbackService.sendFailure(
                    taskToken,
                    originalEx.getClass().getSimpleName(),
                    originalEx.getMessage()
            );
        } catch (Exception cbEx) {
            log.warn("No se pudo enviar SendTaskFailure a Step Functions (posible token expirado en reintento): {}",
                    cbEx.getMessage());
        }
    }
}
