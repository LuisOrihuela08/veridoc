package com.veridoc.backend.service;

import com.veridoc.backend.domain.InvoiceData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.converter.BeanOutputConverter;

import java.math.BigDecimal;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class StructuringServiceTest {

    private BeanOutputConverter<InvoiceData> outputConverter;
    private ChatClient chatClient;
    private StructuringService structuringService;

    @BeforeEach
    void setUp() {
        outputConverter = new BeanOutputConverter<>(InvoiceData.class);
        chatClient = mock(ChatClient.class, RETURNS_DEEP_STUBS);
        structuringService = new StructuringService(chatClient, outputConverter);
    }

    @Test
    @DisplayName("BeanOutputConverter debe generar un JSON Schema con los campos y descripciones de InvoiceData")
    void shouldGenerateJsonSchemaWithDescriptions() {
        String format = outputConverter.getFormat();

        assertThat(format)
                .contains("invoiceNumber")
                .contains("supplierName")
                .contains("totalAmount")
                .contains("items")
                .contains("ISO 4217");
    }

    @Test
    @DisplayName("StructuringService debe convertir la respuesta JSON (incluso envuelta en markdown) a InvoiceData con BigDecimal")
    @SuppressWarnings("unchecked")
    void shouldStructureOcrTextIntoTypedInvoiceData() {
        String llmMarkdownJson = """
                ```json
                {
                  "invoiceNumber": "F001-000999",
                  "issueDate": "2026-12-10",
                  "currency": "USD",
                  "supplierName": "CloudTech Solutions LLC",
                  "supplierTaxId": "99-1234567",
                  "items": [
                    {
                      "description": "Suscripción API",
                      "quantity": 2,
                      "unitPrice": 49.95,
                      "lineTotal": 99.90
                    }
                  ],
                  "subtotal": 99.90,
                  "taxAmount": 17.98,
                  "totalAmount": 117.88
                }
                ```
                """;

        when(chatClient.prompt()
                .user(any(Consumer.class))
                .call()
                .content())
                .thenReturn(llmMarkdownJson);

        InvoiceData result = structuringService.structure("FACTURA F001-000999 CloudTech Solutions TOTAL 117.88");

        assertThat(result.invoiceNumber()).isEqualTo("F001-000999");
        assertThat(result.supplierName()).isEqualTo("CloudTech Solutions LLC");
        assertThat(result.currency()).isEqualTo("USD");
        assertThat(result.items()).hasSize(1);
        assertThat(result.items().get(0).unitPrice()).isEqualByComparingTo(new BigDecimal("49.95"));
        assertThat(result.subtotal()).isEqualByComparingTo(new BigDecimal("99.90"));
        assertThat(result.taxAmount()).isEqualByComparingTo(new BigDecimal("17.98"));
        assertThat(result.totalAmount()).isEqualByComparingTo(new BigDecimal("117.88"));
    }

    @Test
    @DisplayName("Debe rechazar texto OCR vacío o nulo")
    void shouldRejectBlankOcrText() {
        assertThatThrownBy(() -> structuringService.structure("   "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("vacío");
    }
}
