package com.veridoc.backend.service;

import com.veridoc.backend.domain.DocumentStatus;
import com.veridoc.backend.domain.InvoiceData;
import com.veridoc.backend.domain.LineItem;
import com.veridoc.backend.domain.ValidationResult;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Service
public class ValidationService {

    public static final BigDecimal TOLERANCE = new BigDecimal("0.02");

    public ValidationResult validate(InvoiceData data) {
        List<String> discrepancies = new ArrayList<>();

        if (data == null) {
            discrepancies.add("No se pudieron extraer datos estructurados del documento.");
            return new ValidationResult(DocumentStatus.NEEDS_MANUAL_REVIEW, List.copyOf(discrepancies));
        }

        // Regla 1: supplierName e invoiceNumber no nulos ni vacíos
        if (isBlank(data.supplierName())) {
            discrepancies.add("El nombre del proveedor (supplierName) es obligatorio y está vacío.");
        }
        if (isBlank(data.invoiceNumber())) {
            discrepancies.add("El número de factura (invoiceNumber) es obligatorio y está vacío.");
        }

        // Regla 2: totalAmount mayor a 0
        if (data.totalAmount() == null || data.totalAmount().compareTo(BigDecimal.ZERO) <= 0) {
            discrepancies.add("El monto total (totalAmount) debe ser mayor a 0.");
        }

        // Regla 3: Si items no está vacío, abs(sum(quantity * unitPrice) - subtotal) <= 0.02
        if (data.items() != null && !data.items().isEmpty()) {
            validateItemsAgainstSubtotal(data.items(), data.subtotal(), discrepancies);
        }

        // Regla 4: abs((subtotal + taxAmount) - totalAmount) <= 0.02
        validateSubtotalAndTaxAgainstTotal(data.subtotal(), data.taxAmount(), data.totalAmount(), discrepancies);

        DocumentStatus status = discrepancies.isEmpty()
                ? DocumentStatus.VALIDATED
                : DocumentStatus.NEEDS_MANUAL_REVIEW;

        return new ValidationResult(status, List.copyOf(discrepancies));
    }

    private void validateItemsAgainstSubtotal(List<LineItem> items, BigDecimal subtotal, List<String> discrepancies) {
        if (subtotal == null) {
            discrepancies.add("El subtotal es nulo y no puede validarse contra la suma de ítems.");
            return;
        }

        BigDecimal calculatedSubtotal = BigDecimal.ZERO;
        boolean hasInvalidItem = false;

        for (int i = 0; i < items.size(); i++) {
            LineItem item = items.get(i);
            if (item == null || item.quantity() == null || item.unitPrice() == null) {
                String label = (item != null && !isBlank(item.description()))
                        ? item.description()
                        : "ítem #" + (i + 1);
                discrepancies.add("El ítem '" + label + "' no tiene quantity o unitPrice válidos.");
                hasInvalidItem = true;
                continue;
            }
            calculatedSubtotal = calculatedSubtotal.add(item.quantity().multiply(item.unitPrice()));
        }

        if (!hasInvalidItem) {
            BigDecimal diff = calculatedSubtotal.subtract(subtotal).abs();
            if (diff.compareTo(TOLERANCE) > 0) {
                discrepancies.add(String.format(
                        "Discrepancia en subtotal: suma de ítems (%s) difiere del subtotal declarado (%s) por %s (tolerancia máx: %s).",
                        calculatedSubtotal.toPlainString(),
                        subtotal.toPlainString(),
                        diff.toPlainString(),
                        TOLERANCE.toPlainString()
                ));
            }
        }
    }

    private void validateSubtotalAndTaxAgainstTotal(
            BigDecimal subtotal,
            BigDecimal taxAmount,
            BigDecimal totalAmount,
            List<String> discrepancies
    ) {
        if (subtotal == null || totalAmount == null) {
            discrepancies.add("No se puede validar (subtotal + taxAmount) contra totalAmount porque faltan montos.");
            return;
        }

        BigDecimal effectiveTax = taxAmount != null ? taxAmount : BigDecimal.ZERO;
        BigDecimal expectedTotal = subtotal.add(effectiveTax);
        BigDecimal diff = expectedTotal.subtract(totalAmount).abs();

        if (diff.compareTo(TOLERANCE) > 0) {
            discrepancies.add(String.format(
                    "Discrepancia en total: subtotal (%s) + impuestos (%s) = %s, pero totalAmount es %s (diferencia: %s, tolerancia máx: %s).",
                    subtotal.toPlainString(),
                    effectiveTax.toPlainString(),
                    expectedTotal.toPlainString(),
                    totalAmount.toPlainString(),
                    diff.toPlainString(),
                    TOLERANCE.toPlainString()
            ));
        }
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
