package com.veridoc.backend.domain;

import java.util.List;

public record ValidationResult(
        DocumentStatus status,
        List<String> discrepancies
) {
    public boolean isValid() {
        return status == DocumentStatus.VALIDATED;
    }
}
