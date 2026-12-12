package com.veridoc.backend.dto;

import com.veridoc.backend.domain.DocumentRecord;
import com.veridoc.backend.domain.DocumentStatus;
import com.veridoc.backend.domain.InvoiceData;

import java.time.Instant;
import java.util.Collections;
import java.util.List;

public record DocumentResponse(
        String documentId,
        String fileName,
        String contentType,
        String rawS3Key,
        String archiveS3Key,
        DocumentStatus status,
        String executionArn,
        InvoiceData invoiceData,
        List<String> discrepancies,
        String errorMessage,
        Instant createdAt,
        Instant updatedAt,
        String previewUrl
) {
    public static DocumentResponse fromRecord(DocumentRecord record, String previewUrl) {
        return new DocumentResponse(
                record.getDocumentId(),
                record.getFileName(),
                record.getContentType(),
                record.getRawS3Key(),
                record.getArchiveS3Key(),
                record.getStatus(),
                record.getExecutionArn(),
                record.getInvoiceData() != null ? record.getInvoiceData().toRecord() : null,
                record.getDiscrepancies() != null ? record.getDiscrepancies() : Collections.emptyList(),
                record.getErrorMessage(),
                record.getCreatedAt(),
                record.getUpdatedAt(),
                previewUrl
        );
    }
}
