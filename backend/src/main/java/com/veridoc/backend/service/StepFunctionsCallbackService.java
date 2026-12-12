package com.veridoc.backend.service;

import com.veridoc.backend.domain.ValidationResult;
import com.veridoc.backend.dto.TaskCallbackPayload;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.services.sfn.SfnClient;
import software.amazon.awssdk.services.sfn.model.SendTaskFailureRequest;
import software.amazon.awssdk.services.sfn.model.SendTaskSuccessRequest;
import tools.jackson.databind.ObjectMapper;

import java.util.Collections;
import java.util.Optional;

@Slf4j
@Service
public class StepFunctionsCallbackService {

    private static final int MAX_ERROR_LENGTH = 256;
    private static final int MAX_CAUSE_LENGTH = 32_000;

    private final Optional<SfnClient> sfnClient;
    private final ObjectMapper objectMapper;
    private final boolean mockStepFunctions;

    public StepFunctionsCallbackService(
            Optional<SfnClient> sfnClient,
            ObjectMapper objectMapper,
            @Value("${veridoc.aws.mock-step-functions:true}") boolean mockStepFunctions
    ) {
        this.sfnClient = sfnClient;
        this.objectMapper = objectMapper;
        this.mockStepFunctions = mockStepFunctions;
    }

    public void sendSuccess(String taskToken, String documentId, ValidationResult validationResult) {
        TaskCallbackPayload payload = new TaskCallbackPayload(
                documentId,
                validationResult.status().name(),
                validationResult.discrepancies() != null ? validationResult.discrepancies() : Collections.emptyList()
        );
        String outputJson = objectMapper.writeValueAsString(payload);

        if (mockStepFunctions || taskToken == null || taskToken.isBlank()) {
            log.info("[MOCK StepFunctions] SendTaskSuccess para documentId={} -> {}", documentId, outputJson);
            return;
        }

        SfnClient client = sfnClient.orElseThrow(() ->
                new IllegalStateException("SfnClient no está disponible y veridoc.aws.mock-step-functions=false."));

        log.info("Enviando SendTaskSuccess a Step Functions para documentId={} con status={}",
                documentId, validationResult.status());

        client.sendTaskSuccess(SendTaskSuccessRequest.builder()
                .taskToken(taskToken)
                .output(outputJson)
                .build());
    }

    public void sendFailure(String taskToken, String error, String cause) {
        String safeError = truncate(error != null && !error.isBlank() ? error : "DocumentProcessingError", MAX_ERROR_LENGTH);
        String safeCause = truncate(cause != null ? cause : "Error desconocido procesando el documento", MAX_CAUSE_LENGTH);

        if (mockStepFunctions || taskToken == null || taskToken.isBlank()) {
            log.warn("[MOCK StepFunctions] SendTaskFailure -> error={}, cause={}", safeError, safeCause);
            return;
        }

        SfnClient client = sfnClient.orElseThrow(() ->
                new IllegalStateException("SfnClient no está disponible y veridoc.aws.mock-step-functions=false."));

        log.error("Enviando SendTaskFailure a Step Functions -> error={}, cause={}", safeError, safeCause);

        client.sendTaskFailure(SendTaskFailureRequest.builder()
                .taskToken(taskToken)
                .error(safeError)
                .cause(safeCause)
                .build());
    }

    private String truncate(String value, int maxLength) {
        if (value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength - 3) + "...";
    }
}
