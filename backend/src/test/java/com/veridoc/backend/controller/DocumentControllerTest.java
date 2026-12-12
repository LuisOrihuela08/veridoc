package com.veridoc.backend.controller;

import com.veridoc.backend.domain.DocumentStatus;
import com.veridoc.backend.dto.DocumentResponse;
import com.veridoc.backend.dto.UploadUrlRequest;
import com.veridoc.backend.dto.UploadUrlResponse;
import com.veridoc.backend.exception.DocumentNotFoundException;
import com.veridoc.backend.exception.InvalidDocumentStateException;
import com.veridoc.backend.service.DocumentService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.Collections;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {DocumentController.class, GlobalExceptionHandler.class})
class DocumentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private DocumentService documentService;

    @Test
    @DisplayName("POST /api/documents/upload-url retorna 201 con documentId, uploadUrl y s3Key")
    void shouldReturnCreatedUploadUrl() throws Exception {
        UploadUrlResponse response = new UploadUrlResponse(
                "doc-123",
                "http://localhost:4566/veridoc-documents-local/raw/doc-123/factura.pdf?X-Amz-Signature=abc",
                "raw/doc-123/factura.pdf"
        );
        when(documentService.createUploadUrl(any(UploadUrlRequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/documents/upload-url")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fileName": "factura.pdf",
                                  "contentType": "application/pdf"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.documentId").value("doc-123"))
                .andExpect(jsonPath("$.s3Key").value("raw/doc-123/factura.pdf"))
                .andExpect(jsonPath("$.uploadUrl").isNotEmpty());
    }

    @Test
    @DisplayName("POST /api/documents/upload-url retorna 400 cuando faltan campos obligatorios")
    void shouldReturn400WhenRequestInvalid() throws Exception {
        mockMvc.perform(post("/api/documents/upload-url")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fileName": "",
                                  "contentType": ""
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Error de validación"));
    }

    @Test
    @DisplayName("GET /api/documents lista documentos filtrados por estado")
    void shouldListDocumentsByStatus() throws Exception {
        DocumentResponse doc = sampleResponse("doc-1", DocumentStatus.VALIDATED, null);
        when(documentService.listDocuments(DocumentStatus.VALIDATED)).thenReturn(List.of(doc));

        mockMvc.perform(get("/api/documents").param("status", "VALIDATED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].documentId").value("doc-1"))
                .andExpect(jsonPath("$[0].status").value("VALIDATED"));
    }

    @Test
    @DisplayName("GET /api/documents/{id} retorna 200 con previewUrl o 404 si no existe")
    void shouldGetDocumentOrReturn404() throws Exception {
        DocumentResponse doc = sampleResponse("doc-1", DocumentStatus.VALIDATED, "http://localhost:4566/preview");
        when(documentService.getDocument("doc-1")).thenReturn(doc);
        when(documentService.getDocument("missing")).thenThrow(new DocumentNotFoundException("missing"));

        mockMvc.perform(get("/api/documents/doc-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.previewUrl").value("http://localhost:4566/preview"));

        mockMvc.perform(get("/api/documents/missing"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Documento no encontrado"));
    }

    @Test
    @DisplayName("PATCH /api/documents/{id}/approve retorna 200 o 409 si el estado no permite aprobación")
    void shouldApproveOrReturnConflict() throws Exception {
        DocumentResponse approved = sampleResponse("doc-2", DocumentStatus.VALIDATED, null);
        when(documentService.approveDocument("doc-2")).thenReturn(approved);
        when(documentService.approveDocument("doc-3"))
                .thenThrow(new InvalidDocumentStateException("Estado actual: PENDING"));

        mockMvc.perform(patch("/api/documents/doc-2/approve"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("VALIDATED"));

        mockMvc.perform(patch("/api/documents/doc-3/approve"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Estado de documento inválido"));
    }

    @Test
    @DisplayName("DELETE /api/documents/{id} retorna 204 No Content")
    void shouldDeleteDocument() throws Exception {
        doNothing().when(documentService).deleteDocument("doc-1");

        mockMvc.perform(delete("/api/documents/doc-1"))
                .andExpect(status().isNoContent());
    }

    private DocumentResponse sampleResponse(String id, DocumentStatus status, String previewUrl) {
        Instant now = Instant.parse("2026-12-11T00:00:00Z");
        return new DocumentResponse(
                id,
                "factura.pdf",
                "application/pdf",
                "raw/" + id + "/factura.pdf",
                null,
                status,
                null,
                null,
                Collections.emptyList(),
                null,
                now,
                now,
                previewUrl
        );
    }
}
