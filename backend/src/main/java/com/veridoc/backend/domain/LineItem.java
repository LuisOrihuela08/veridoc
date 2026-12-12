package com.veridoc.backend.domain;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;

import java.math.BigDecimal;

public record LineItem(
        @JsonPropertyDescription("Descripción del producto o servicio facturado")
        String description,

        @JsonPropertyDescription("Cantidad numérica del ítem (ej. 2 o 1.5)")
        BigDecimal quantity,

        @JsonPropertyDescription("Precio unitario del ítem sin incluir impuestos, en formato decimal")
        BigDecimal unitPrice,

        @JsonPropertyDescription("Importe total de la línea (quantity * unitPrice) en formato decimal")
        BigDecimal lineTotal
) {
}
