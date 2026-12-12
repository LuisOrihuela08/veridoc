package com.veridoc.backend.dto;

public record UploadUrlResponse(
        String documentId,
        String uploadUrl,
        String s3Key
) {
}
