package com.veridoc.backend.controller;

import com.veridoc.backend.domain.DocumentStatus;
import com.veridoc.backend.dto.DocumentResponse;
import com.veridoc.backend.dto.UploadUrlRequest;
import com.veridoc.backend.dto.UploadUrlResponse;
import com.veridoc.backend.service.DocumentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/documents")
@RequiredArgsConstructor
@Tag(name = "Documents", description = "Gestión de facturas y comprobantes en VeriDoc")
public class DocumentController {

    private final DocumentService documentService;

    @PostMapping("/upload-url")
    @Operation(summary = "Genera una URL prefirmada de S3 para subir un documento y crea su registro PENDING")
    public ResponseEntity<UploadUrlResponse> createUploadUrl(@Valid @RequestBody UploadUrlRequest request) {
        UploadUrlResponse response = documentService.createUploadUrl(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    @Operation(summary = "Lista documentos ordenados por fecha de creación descendente, con filtro opcional por estado")
    public ResponseEntity<List<DocumentResponse>> listDocuments(
            @RequestParam(required = false) DocumentStatus status
    ) {
        return ResponseEntity.ok(documentService.listDocuments(status));
    }

    @GetMapping("/{documentId}")
    @Operation(summary = "Obtiene el detalle completo del documento junto a su URL temporal de vista previa (15 min)")
    public ResponseEntity<DocumentResponse> getDocument(@PathVariable String documentId) {
        return ResponseEntity.ok(documentService.getDocument(documentId));
    }

    @PatchMapping("/{documentId}/approve")
    @Operation(summary = "Aprueba manualmente un documento en NEEDS_MANUAL_REVIEW y lo cambia a VALIDATED")
    public ResponseEntity<DocumentResponse> approveDocument(@PathVariable String documentId) {
        return ResponseEntity.ok(documentService.approveDocument(documentId));
    }

    @DeleteMapping("/{documentId}")
    @Operation(summary = "Elimina el archivo en S3 y el registro del documento en DynamoDB")
    public ResponseEntity<Void> deleteDocument(@PathVariable String documentId) {
        documentService.deleteDocument(documentId);
        return ResponseEntity.noContent().build();
    }
}
