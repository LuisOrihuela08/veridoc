package com.veridoc.backend.service;

import com.veridoc.backend.domain.InvoiceData;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.converter.BeanOutputConverter;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class StructuringService {

    private static final String USER_PROMPT_TEMPLATE = """
            Extrae los datos estructurados de la siguiente factura obtenida por OCR:

            --- INICIO OCR ---
            {ocrText}
            --- FIN OCR ---

            {format}
            """;

    private final ChatClient invoiceChatClient;
    private final BeanOutputConverter<InvoiceData> invoiceOutputConverter;

    public InvoiceData structure(String rawOcrText) {
        if (rawOcrText == null || rawOcrText.isBlank()) {
            throw new IllegalArgumentException("El texto OCR no puede estar vacío.");
        }

        String formatInstructions = invoiceOutputConverter.getFormat();

        log.debug("Enviando texto OCR ({} caracteres) al LLM con BeanOutputConverter<InvoiceData>", rawOcrText.length());

        String rawJsonResponse = invoiceChatClient.prompt()
                .user(userSpec -> userSpec
                        .text(USER_PROMPT_TEMPLATE)
                        .param("ocrText", rawOcrText)
                        .param("format", formatInstructions))
                .call()
                .content();

        if (rawJsonResponse == null || rawJsonResponse.isBlank()) {
            throw new IllegalStateException("El LLM devolvió una respuesta vacía al estructurar la factura.");
        }

        log.debug("Respuesta cruda del LLM: {}", rawJsonResponse);
        return invoiceOutputConverter.convert(rawJsonResponse);
    }
}
