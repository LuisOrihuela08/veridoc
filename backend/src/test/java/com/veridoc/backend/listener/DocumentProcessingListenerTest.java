package com.veridoc.backend.listener;

import com.veridoc.backend.domain.DocumentRecord;
import com.veridoc.backend.domain.DocumentStatus;
import com.veridoc.backend.domain.InvoiceData;
import com.veridoc.backend.domain.LineItem;
import com.veridoc.backend.domain.ValidationResult;
import com.veridoc.backend.dto.DocumentProcessingMessage;
import com.veridoc.backend.repository.DocumentRepository;
import com.veridoc.backend.service.StepFunctionsCallbackService;
import com.veridoc.backend.service.StructuringService;
import com.veridoc.backend.service.TextractService;
import com.veridoc.backend.service.ValidationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DocumentProcessingListenerTest {

    private DocumentRepository documentRepository;
    private TextractService textractService;
    private StructuringService structuringService;
    private ValidationService validationService;
    private StepFunctionsCallbackService callbackService;
    private DocumentProcessingListener listener;

    @BeforeEach
    void setUp() {
        documentRepository = mock(DocumentRepository.class);
        textractService = mock(TextractService.class);
        structuringService = mock(StructuringService.class);
        validationService = new ValidationService();
        callbackService = mock(StepFunctionsCallbackService.class);

        listener = new DocumentProcessingListener(
                documentRepository,
                textractService,
                structuringService,
                validationService,
                callbackService
        );
    }

    @Test
    @DisplayName("Pipeline exitoso con factura consistente guarda VALIDATED y envía SendTaskSuccess")
    void shouldProcessValidInvoiceEndToEnd() {
        DocumentRecord existing = pendingRecord("doc-1");
        InvoiceData validInvoice = new InvoiceData(
                "F001-000123",
                "2026-12-11",
                "USD",
                "Acme Cloud Corp",
                "20123456789",
                List.of(new LineItem("Hosting", new BigDecimal("2"), new BigDecimal("50.00"), new BigDecimal("100.00"))),
                new BigDecimal("100.00"),
                new BigDecimal("18.00"),
                new BigDecimal("118.00")
        );

        when(documentRepository.findById("doc-1")).thenReturn(Optional.of(existing));
        when(textractService.extractExpenseText("veridoc-bucket", "raw/doc-1/factura.pdf"))
                .thenReturn("RAW OCR TEXT");
        when(structuringService.structure("RAW OCR TEXT")).thenReturn(validInvoice);

        listener.processDocument(new DocumentProcessingMessage("token-1", "doc-1", "veridoc-bucket", "raw/doc-1/factura.pdf"));

        assertThat(existing.getStatus()).isEqualTo(DocumentStatus.VALIDATED);
        assertThat(existing.getDiscrepancies()).isEmpty();
        assertThat(existing.getInvoiceData()).isNotNull();
        assertThat(existing.getInvoiceData().getInvoiceNumber()).isEqualTo("F001-000123");

        verify(documentRepository, times(2)).save(existing);
        verify(callbackService).sendSuccess(eq("token-1"), eq("doc-1"), eq(new ValidationResult(DocumentStatus.VALIDATED, List.of())));
    }

    @Test
    @DisplayName("Pipeline con discrepancia financiera guarda NEEDS_MANUAL_REVIEW y envía SendTaskSuccess con discrepancias")
    void shouldFlagNeedsManualReviewWhenDiscrepancyFound() {
        DocumentRecord existing = pendingRecord("doc-2");
        InvoiceData mismatchedInvoice = new InvoiceData(
                "F001-000888",
                "2026-12-11",
                "USD",
                "CloudTech SAC",
                "20601234567",
                List.of(new LineItem("Servidor", new BigDecimal("2"), new BigDecimal("75.00"), new BigDecimal("150.00"))),
                new BigDecimal("150.00"),
                new BigDecimal("27.00"),
                new BigDecimal("200.00")
        );

        when(documentRepository.findById("doc-2")).thenReturn(Optional.of(existing));
        when(textractService.extractExpenseText("veridoc-bucket", "raw/doc-2/discrepancy.pdf"))
                .thenReturn("RAW OCR MISMATCH");
        when(structuringService.structure("RAW OCR MISMATCH")).thenReturn(mismatchedInvoice);

        listener.processDocument(new DocumentProcessingMessage("token-2", "doc-2", "veridoc-bucket", "raw/doc-2/discrepancy.pdf"));

        assertThat(existing.getStatus()).isEqualTo(DocumentStatus.NEEDS_MANUAL_REVIEW);
        assertThat(existing.getDiscrepancies()).hasSize(1);
        verify(callbackService).sendSuccess(eq("token-2"), eq("doc-2"), any(ValidationResult.class));
    }

    @Test
    @DisplayName("Error técnico en Textract/LLM marca FAILED en DynamoDB, envía SendTaskFailure y relanza para DLQ")
    void shouldMarkFailedAndSendFailureOnTechnicalError() {
        DocumentRecord existing = pendingRecord("doc-3");

        when(documentRepository.findById("doc-3")).thenReturn(Optional.of(existing));
        when(textractService.extractExpenseText("veridoc-bucket", "raw/doc-3/corrupt.pdf"))
                .thenThrow(new IllegalStateException("Textract timeout"));

        DocumentProcessingMessage msg = new DocumentProcessingMessage("token-3", "doc-3", "veridoc-bucket", "raw/doc-3/corrupt.pdf");

        assertThatThrownBy(() -> listener.processDocument(msg))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Textract timeout");

        assertThat(existing.getStatus()).isEqualTo(DocumentStatus.FAILED);
        assertThat(existing.getErrorMessage()).isEqualTo("Textract timeout");
        verify(callbackService).sendFailure("token-3", "IllegalStateException", "Textract timeout");
    }

    private DocumentRecord pendingRecord(String documentId) {
        return DocumentRecord.builder()
                .documentId(documentId)
                .fileName("factura.pdf")
                .contentType("application/pdf")
                .rawS3Key("raw/" + documentId + "/factura.pdf")
                .status(DocumentStatus.PENDING)
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();
    }
}
