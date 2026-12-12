package com.veridoc.backend.dto;

import java.util.List;

public record TaskCallbackPayload(
        String documentId,
        String validationStatus,
        List<String> discrepancies
) {
}
