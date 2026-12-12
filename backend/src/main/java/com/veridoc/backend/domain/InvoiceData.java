package com.veridoc.backend.domain;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;

import java.math.BigDecimal;
import java.util.List;

public record InvoiceData(
        @JsonPropertyDescription("Número o código único de la factura/boleta (ej. F001-000123)")
        String invoiceNumber,

        @JsonPropertyDescription("Fecha de emisión en formato ISO YYYY-MM-DD")
        String issueDate,

        @JsonPropertyDescription("Código de moneda ISO 4217 (ej. USD, PEN, EUR)")
        String currency,

        @JsonPropertyDescription("Nombre o razón social del proveedor emisor")
        String supplierName,

        @JsonPropertyDescription("Identificador fiscal del proveedor (RUC, TAX ID, NIF, EIN)")
        String supplierTaxId,

        @JsonPropertyDescription("Lista de ítems o líneas detalladas en el comprobante")
        List<LineItem> items,

        @JsonPropertyDescription("Subtotal antes de impuestos en formato decimal")
        BigDecimal subtotal,

        @JsonPropertyDescription("Monto total de impuestos (IGV, IVA, Sales Tax) en formato decimal")
        BigDecimal taxAmount,

        @JsonPropertyDescription("Monto total final a pagar (subtotal + taxAmount) en formato decimal")
        BigDecimal totalAmount
) {
}
