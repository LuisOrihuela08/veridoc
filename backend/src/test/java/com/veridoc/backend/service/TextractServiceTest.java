package com.veridoc.backend.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import software.amazon.awssdk.services.textract.TextractClient;
import software.amazon.awssdk.services.textract.model.AnalyzeExpenseRequest;
import software.amazon.awssdk.services.textract.model.AnalyzeExpenseResponse;
import software.amazon.awssdk.services.textract.model.ExpenseDetection;
import software.amazon.awssdk.services.textract.model.ExpenseDocument;
import software.amazon.awssdk.services.textract.model.ExpenseField;
import software.amazon.awssdk.services.textract.model.ExpenseType;
import software.amazon.awssdk.services.textract.model.LineItemFields;
import software.amazon.awssdk.services.textract.model.LineItemGroup;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TextractServiceTest {

    @Test
    @DisplayName("Modo mock (local) debe retornar factura consistente de ejemplo sin requerir TextractClient")
    void shouldReturnMockInvoiceInLocalMode() {
        TextractService service = new TextractService(Optional.empty(), true);

        String ocrText = service.extractExpenseText("veridoc-documents-local", "raw/doc-1/factura.pdf");

        assertThat(ocrText)
                .contains("VENDOR_NAME: Acme Cloud Corp")
                .contains("INVOICE_RECEIPT_ID: F001-000123")
                .contains("TOTAL: 188.80")
                .contains("Hosting EC2");
    }

    @Test
    @DisplayName("Modo mock (local) con 'discrepancy' en el nombre retorna factura con descuadre para probar revisión manual")
    void shouldReturnDiscrepancyMockInvoiceWhenFileNameMatches() {
        TextractService service = new TextractService(Optional.empty(), true);

        String ocrText = service.extractExpenseText("veridoc-documents-local", "raw/doc-2/factura-discrepancy.pdf");

        assertThat(ocrText)
                .contains("SUBTOTAL: 150.00")
                .contains("TAX: 27.00")
                .contains("TOTAL: 200.00");
    }

    @Test
    @DisplayName("Modo prod debe invocar AnalyzeExpense sobre S3 y formatear SummaryFields y LineItemGroups")
    void shouldCallTextractAnalyzeExpenseAndFormatOutputInProdMode() {
        TextractClient mockClient = mock(TextractClient.class);

        AnalyzeExpenseResponse fakeResponse = AnalyzeExpenseResponse.builder()
                .expenseDocuments(List.of(
                        ExpenseDocument.builder()
                                .summaryFields(List.of(
                                        expenseField("VENDOR_NAME", "Proveedor Real SA"),
                                        expenseField("INVOICE_RECEIPT_ID", "F002-000456"),
                                        expenseField("TOTAL", "118.00")
                                ))
                                .lineItemGroups(List.of(
                                        LineItemGroup.builder()
                                                .lineItems(List.of(
                                                        LineItemFields.builder()
                                                                .lineItemExpenseFields(List.of(
                                                                        expenseField("ITEM", "Licencia Anual"),
                                                                        expenseField("QUANTITY", "1"),
                                                                        expenseField("PRICE", "100.00")
                                                                ))
                                                                .build()
                                                ))
                                                .build()
                                ))
                                .build()
                ))
                .build();

        when(mockClient.analyzeExpense(any(AnalyzeExpenseRequest.class))).thenReturn(fakeResponse);

        TextractService service = new TextractService(Optional.of(mockClient), false);
        String result = service.extractExpenseText("veridoc-prod-bucket", "raw/doc-9/real.pdf");

        ArgumentCaptor<AnalyzeExpenseRequest> captor = ArgumentCaptor.forClass(AnalyzeExpenseRequest.class);
        verify(mockClient).analyzeExpense(captor.capture());

        assertThat(captor.getValue().document().s3Object().bucket()).isEqualTo("veridoc-prod-bucket");
        assertThat(captor.getValue().document().s3Object().name()).isEqualTo("raw/doc-9/real.pdf");

        assertThat(result)
                .contains("=== SUMMARY FIELDS ===")
                .contains("VENDOR_NAME: Proveedor Real SA")
                .contains("INVOICE_RECEIPT_ID: F002-000456")
                .contains("TOTAL: 118.00")
                .contains("=== LINE ITEMS ===")
                .contains("Line 1: ITEM=Licencia Anual | QUANTITY=1 | PRICE=100.00");
    }

    @Test
    @DisplayName("Debe rechazar bucket o s3Key vacíos")
    void shouldRejectBlankBucketOrKey() {
        TextractService service = new TextractService(Optional.empty(), true);

        assertThatThrownBy(() -> service.extractExpenseText("", "raw/doc-1/a.pdf"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.extractExpenseText("bucket", "   "))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private ExpenseField expenseField(String type, String value) {
        return ExpenseField.builder()
                .type(ExpenseType.builder().text(type).build())
                .valueDetection(ExpenseDetection.builder().text(value).build())
                .build();
    }
}
