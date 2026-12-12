package com.veridoc.backend.service;

import com.veridoc.backend.domain.DocumentStatus;
import com.veridoc.backend.domain.ValidationResult;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import software.amazon.awssdk.services.sfn.SfnClient;
import software.amazon.awssdk.services.sfn.model.SendTaskFailureRequest;
import software.amazon.awssdk.services.sfn.model.SendTaskSuccessRequest;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class StepFunctionsCallbackServiceTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    @DisplayName("Modo mock (local) no requiere SfnClient y registra callbacks sin errores")
    void shouldNotCallAwsInMockMode() {
        SfnClient sfnClient = mock(SfnClient.class);
        StepFunctionsCallbackService service = new StepFunctionsCallbackService(Optional.of(sfnClient), objectMapper, true);

        service.sendSuccess("token-123", "doc-1", new ValidationResult(DocumentStatus.VALIDATED, List.of()));
        service.sendFailure("token-123", "TextractError", "Fallo simulado");

        verifyNoInteractions(sfnClient);
    }

    @Test
    @DisplayName("Modo prod sendSuccess envía taskToken y JSON con validationStatus y discrepancies")
    void shouldSendTaskSuccessInProdMode() {
        SfnClient sfnClient = mock(SfnClient.class);
        StepFunctionsCallbackService service = new StepFunctionsCallbackService(Optional.of(sfnClient), objectMapper, false);

        ValidationResult result = new ValidationResult(
                DocumentStatus.NEEDS_MANUAL_REVIEW,
                List.of("Discrepancia en total: diferencia de 23.00")
        );

        service.sendSuccess("real-task-token", "doc-42", result);

        ArgumentCaptor<SendTaskSuccessRequest> captor = ArgumentCaptor.forClass(SendTaskSuccessRequest.class);
        verify(sfnClient).sendTaskSuccess(captor.capture());

        assertThat(captor.getValue().taskToken()).isEqualTo("real-task-token");
        assertThat(captor.getValue().output())
                .contains("\"documentId\":\"doc-42\"")
                .contains("\"validationStatus\":\"NEEDS_MANUAL_REVIEW\"")
                .contains("Discrepancia en total");
    }

    @Test
    @DisplayName("Modo prod sendFailure envía error y cause truncando error a 256 caracteres")
    void shouldSendTaskFailureAndTruncateLongError() {
        SfnClient sfnClient = mock(SfnClient.class);
        StepFunctionsCallbackService service = new StepFunctionsCallbackService(Optional.of(sfnClient), objectMapper, false);

        String longError = "E".repeat(300);
        service.sendFailure("real-task-token", longError, "Timeout llamando a Groq");

        ArgumentCaptor<SendTaskFailureRequest> captor = ArgumentCaptor.forClass(SendTaskFailureRequest.class);
        verify(sfnClient).sendTaskFailure(captor.capture());

        assertThat(captor.getValue().taskToken()).isEqualTo("real-task-token");
        assertThat(captor.getValue().error()).hasSize(256).endsWith("...");
        assertThat(captor.getValue().cause()).isEqualTo("Timeout llamando a Groq");
    }

    @Test
    @DisplayName("Si taskToken es vacío o nulo en prod, omite llamada a SfnClient")
    void shouldSkipWhenTaskTokenBlank() {
        SfnClient sfnClient = mock(SfnClient.class);
        StepFunctionsCallbackService service = new StepFunctionsCallbackService(Optional.of(sfnClient), objectMapper, false);

        service.sendSuccess("   ", "doc-1", new ValidationResult(DocumentStatus.VALIDATED, List.of()));
        service.sendFailure(null, "Err", "Cause");

        verifyNoInteractions(sfnClient);
    }
}
