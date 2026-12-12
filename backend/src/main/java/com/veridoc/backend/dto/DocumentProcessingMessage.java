package com.veridoc.backend.dto;

public record DocumentProcessingMessage(
        String taskToken,
        String documentId,
        String bucket,
        String key
) {
}
