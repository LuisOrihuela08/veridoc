package com.veridoc.backend.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.services.textract.TextractClient;
import software.amazon.awssdk.services.textract.model.AnalyzeExpenseRequest;
import software.amazon.awssdk.services.textract.model.AnalyzeExpenseResponse;
import software.amazon.awssdk.services.textract.model.Document;
import software.amazon.awssdk.services.textract.model.ExpenseDocument;
import software.amazon.awssdk.services.textract.model.ExpenseField;
import software.amazon.awssdk.services.textract.model.LineItemFields;
import software.amazon.awssdk.services.textract.model.LineItemGroup;
import software.amazon.awssdk.services.textract.model.S3Object;

import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;

@Slf4j
@Service
public class TextractService {

    private final Optional<TextractClient> textractClient;
    private final boolean mockTextract;

    public TextractService(
            Optional<TextractClient> textractClient,
            @Value("${veridoc.aws.mock-textract:true}") boolean mockTextract
    ) {
        this.textractClient = textractClient;
        this.mockTextract = mockTextract;
    }

    public String extractExpenseText(String bucket, String s3Key) {
        if (bucket == null || bucket.isBlank() || s3Key == null || s3Key.isBlank()) {
            throw new IllegalArgumentException("Tanto bucket como s3Key son obligatorios para ejecutar Textract.");
        }

        if (mockTextract) {
            log.info("[MOCK Textract] Simulando AnalyzeExpense para s3://{}/{}", bucket, s3Key);
            return buildMockExpenseText(s3Key);
        }

        TextractClient client = textractClient.orElseThrow(() ->
                new IllegalStateException("TextractClient no está disponible y veridoc.aws.mock-textract=false."));

        log.info("Ejecutando Amazon Textract AnalyzeExpense sobre s3://{}/{}", bucket, s3Key);

        AnalyzeExpenseRequest request = AnalyzeExpenseRequest.builder()
                .document(Document.builder()
                        .s3Object(S3Object.builder()
                                .bucket(bucket)
                                .name(s3Key)
                                .build())
                        .build())
                .build();

        AnalyzeExpenseResponse response = client.analyzeExpense(request);
        String formatted = formatExpenseResponse(response);

        if (formatted.isBlank()) {
            throw new IllegalStateException("Amazon Textract no pudo extraer campos de gasto para s3://" + bucket + "/" + s3Key);
        }

        return formatted;
    }

    String formatExpenseResponse(AnalyzeExpenseResponse response) {
        if (response == null || response.expenseDocuments() == null || response.expenseDocuments().isEmpty()) {
            return "";
        }

        StringBuilder sb = new StringBuilder();
        for (ExpenseDocument doc : response.expenseDocuments()) {
            if (doc.summaryFields() != null && !doc.summaryFields().isEmpty()) {
                sb.append("=== SUMMARY FIELDS ===\n");
                for (ExpenseField field : doc.summaryFields()) {
                    String type = field.type() != null ? field.type().text() : "UNKNOWN";
                    String value = field.valueDetection() != null ? field.valueDetection().text() : "";
                    if (value != null && !value.isBlank()) {
                        sb.append(type).append(": ").append(value.trim()).append("\n");
                    }
                }
            }

            if (doc.lineItemGroups() != null && !doc.lineItemGroups().isEmpty()) {
                sb.append("\n=== LINE ITEMS ===\n");
                int lineNumber = 1;
                for (LineItemGroup group : doc.lineItemGroups()) {
                    if (group.lineItems() == null) {
                        continue;
                    }
                    for (LineItemFields item : group.lineItems()) {
                        if (item.lineItemExpenseFields() == null || item.lineItemExpenseFields().isEmpty()) {
                            continue;
                        }
                        String lineSummary = item.lineItemExpenseFields().stream()
                                .filter(f -> f.valueDetection() != null && f.valueDetection().text() != null && !f.valueDetection().text().isBlank())
                                .map(f -> (f.type() != null ? f.type().text() : "FIELD") + "=" + f.valueDetection().text().trim())
                                .collect(Collectors.joining(" | "));

                        if (!lineSummary.isBlank()) {
                            sb.append("Line ").append(lineNumber++).append(": ").append(lineSummary).append("\n");
                        }
                    }
                }
            }
        }

        return sb.toString().trim();
    }

    private String buildMockExpenseText(String s3Key) {
        // Permite probar fácilmente ambos flujos (VALIDATED y NEEDS_MANUAL_REVIEW) en local según el nombre del archivo
        if (s3Key.toLowerCase(Locale.ROOT).contains("discrepancy")) {
            return """
                    === SUMMARY FIELDS ===
                    VENDOR_NAME: CloudTech Solutions SAC
                    TAX_PAYER_ID: 20601234567
                    INVOICE_RECEIPT_ID: F001-000888
                    INVOICE_RECEIPT_DATE: 2026-12-11
                    CURRENCY: USD
                    SUBTOTAL: 150.00
                    TAX: 27.00
                    TOTAL: 200.00

                    === LINE ITEMS ===
                    Line 1: ITEM=Servidor Cloud EC2 | QUANTITY=2 | UNIT_PRICE=75.00 | PRICE=150.00
                    """;
        }

        return """
                === SUMMARY FIELDS ===
                VENDOR_NAME: Acme Cloud Corp
                TAX_PAYER_ID: 20123456789
                INVOICE_RECEIPT_ID: F001-000123
                INVOICE_RECEIPT_DATE: 2026-12-11
                CURRENCY: USD
                SUBTOTAL: 160.00
                TAX: 28.80
                TOTAL: 188.80

                === LINE ITEMS ===
                Line 1: ITEM=Hosting EC2 | QUANTITY=2 | UNIT_PRICE=50.00 | PRICE=100.00
                Line 2: ITEM=Soporte Tecnico | QUANTITY=1.5 | UNIT_PRICE=40.00 | PRICE=60.00
                """;
    }
}
