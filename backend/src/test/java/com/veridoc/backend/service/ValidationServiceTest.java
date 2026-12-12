package com.veridoc.backend.service;

import com.veridoc.backend.domain.DocumentStatus;
import com.veridoc.backend.domain.InvoiceData;
import com.veridoc.backend.domain.LineItem;
import com.veridoc.backend.domain.ValidationResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ValidationServiceTest {

    private ValidationService validationService;

    @BeforeEach
    void setUp() {
        validationService = new ValidationService();
    }

    @Test
    @DisplayName("Factura consistente con ítems exactos debe quedar VALIDATED")
    void shouldValidateConsistentInvoice() {
        InvoiceData invoice = new InvoiceData(
                "F001-000123",
                "2026-12-10",
                "USD",
                "Acme Cloud Corp",
                "20123456789",
                List.of(
                        new LineItem("Hosting EC2", new BigDecimal("2"), new BigDecimal("50.00"), new BigDecimal("100.00")),
                        new LineItem("Soporte Técnico", new BigDecimal("1.5"), new BigDecimal("40.00"), new BigDecimal("60.00"))
                ),
                new BigDecimal("160.00"),
                new BigDecimal("28.80"),
                new BigDecimal("188.80")
        );

        ValidationResult result = validationService.validate(invoice);

        assertThat(result.status()).isEqualTo(DocumentStatus.VALIDATED);
        assertThat(result.isValid()).isTrue();
        assertThat(result.discrepancies()).isEmpty();
    }

    @Test
    @DisplayName("Diferencia exacta dentro de la tolerancia de redondeo (0.02) debe quedar VALIDATED")
    void shouldAcceptRoundingWithinTolerance() {
        // 3 * 33.33 = 99.99 vs subtotal 100.00 (diff = 0.01 <= 0.02)
        // 100.00 + 18.00 = 118.00 vs total 118.02 (diff = 0.02 <= 0.02)
        InvoiceData invoice = new InvoiceData(
                "F001-000124",
                "2026-12-10",
                "PEN",
                "Proveedor SAC",
                "20987654321",
                List.of(new LineItem("Licencia Mensual", new BigDecimal("3"), new BigDecimal("33.33"), new BigDecimal("99.99"))),
                new BigDecimal("100.00"),
                new BigDecimal("18.00"),
                new BigDecimal("118.02")
        );

        ValidationResult result = validationService.validate(invoice);

        assertThat(result.status()).isEqualTo(DocumentStatus.VALIDATED);
        assertThat(result.discrepancies()).isEmpty();
    }

    @Test
    @DisplayName("Factura sin ítems pero con subtotal + tax == total debe quedar VALIDATED")
    void shouldValidateInvoiceWithoutLineItems() {
        InvoiceData invoice = new InvoiceData(
                "B001-000500",
                "2026-12-10",
                "USD",
                "Servicios Generales SA",
                "20555555551",
                Collections.emptyList(),
                new BigDecimal("200.00"),
                new BigDecimal("0.00"),
                new BigDecimal("200.00")
        );

        ValidationResult result = validationService.validate(invoice);

        assertThat(result.status()).isEqualTo(DocumentStatus.VALIDATED);
        assertThat(result.discrepancies()).isEmpty();
    }

    @Test
    @DisplayName("Diferencia en suma de ítems mayor a 0.02 debe marcar NEEDS_MANUAL_REVIEW")
    void shouldFlagSubtotalMismatchBeyondTolerance() {
        // 2 * 50.00 = 100.00 vs subtotal declarado 105.00 (diff = 5.00 > 0.02)
        InvoiceData invoice = new InvoiceData(
                "F001-000125",
                "2026-12-10",
                "USD",
                "Acme Cloud Corp",
                "20123456789",
                List.of(new LineItem("Servicio A", new BigDecimal("2"), new BigDecimal("50.00"), new BigDecimal("100.00"))),
                new BigDecimal("105.00"),
                new BigDecimal("18.90"),
                new BigDecimal("123.90")
        );

        ValidationResult result = validationService.validate(invoice);

        assertThat(result.status()).isEqualTo(DocumentStatus.NEEDS_MANUAL_REVIEW);
        assertThat(result.isValid()).isFalse();
        assertThat(result.discrepancies())
                .hasSize(1)
                .first()
                .asString()
                .contains("Discrepancia en subtotal");
    }

    @Test
    @DisplayName("Diferencia en (subtotal + taxAmount) vs totalAmount mayor a 0.02 debe marcar NEEDS_MANUAL_REVIEW")
    void shouldFlagTotalMismatchBeyondTolerance() {
        // 100.00 + 18.00 = 118.00 vs total 118.03 (diff = 0.03 > 0.02)
        InvoiceData invoice = new InvoiceData(
                "F001-000126",
                "2026-12-10",
                "USD",
                "Acme Cloud Corp",
                "20123456789",
                List.of(new LineItem("Servicio A", new BigDecimal("1"), new BigDecimal("100.00"), new BigDecimal("100.00"))),
                new BigDecimal("100.00"),
                new BigDecimal("18.00"),
                new BigDecimal("118.03")
        );

        ValidationResult result = validationService.validate(invoice);

        assertThat(result.status()).isEqualTo(DocumentStatus.NEEDS_MANUAL_REVIEW);
        assertThat(result.discrepancies())
                .hasSize(1)
                .first()
                .asString()
                .contains("Discrepancia en total");
    }

    @Test
    @DisplayName("Falta de supplierName, invoiceNumber y total <= 0 debe acumular todas las discrepancias")
    void shouldAccumulateAllMissingFieldDiscrepancies() {
        InvoiceData invoice = new InvoiceData(
                "   ",
                "2026-12-10",
                "USD",
                null,
                null,
                Collections.emptyList(),
                new BigDecimal("0.00"),
                new BigDecimal("0.00"),
                new BigDecimal("0.00")
        );

        ValidationResult result = validationService.validate(invoice);

        assertThat(result.status()).isEqualTo(DocumentStatus.NEEDS_MANUAL_REVIEW);
        assertThat(result.discrepancies()).hasSize(3);
    }

    @Test
    @DisplayName("InvoiceData nulo no debe lanzar NullPointerException")
    void shouldHandleNullInvoiceDataGracefully() {
        ValidationResult result = validationService.validate(null);

        assertThat(result.status()).isEqualTo(DocumentStatus.NEEDS_MANUAL_REVIEW);
        assertThat(result.discrepancies()).hasSize(1);
    }
}
