package com.veridoc.backend.config;

import com.veridoc.backend.domain.InvoiceData;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.converter.BeanOutputConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class SpringAiConfig {

    private static final String SYSTEM_PROMPT = """
            Eres un motor de extracción financiera de alta precisión para la plataforma VeriDoc.
            Tu única tarea es analizar texto proveniente de OCR (Amazon Textract) de facturas, boletas u órdenes de compra
            y devolver ÚNICAMENTE un objeto JSON válido que cumpla estrictamente con el esquema solicitado.
            Reglas estrictas:
            - No inventes valores que no aparezcan en el texto; si un campo no existe, usa null (o lista vacía [] para items).
            - Todos los montos y cantidades deben ser números decimales puros sin símbolos de moneda ni separadores de miles (ej. 1250.50).
            - Normaliza la fecha al formato ISO YYYY-MM-DD cuando sea posible.
            - No incluyas explicaciones ni texto adicional fuera del JSON.
            """;

    @Bean
    public ChatClient invoiceChatClient(ChatClient.Builder chatClientBuilder) {
        return chatClientBuilder
                .defaultSystem(SYSTEM_PROMPT)
                .build();
    }

    @Bean
    public BeanOutputConverter<InvoiceData> invoiceOutputConverter() {
        return new BeanOutputConverter<>(InvoiceData.class);
    }
}
