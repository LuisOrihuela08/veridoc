package com.veridoc.backend.dto;

import jakarta.validation.constraints.NotBlank;

public record UploadUrlRequest(
        @NotBlank(message = "El nombre del archivo (fileName) es obligatorio")
        String fileName,

        @NotBlank(message = "El tipo de contenido (contentType) es obligatorio")
        String contentType
) {
}
