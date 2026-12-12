package com.veridoc.backend.service;

import com.veridoc.backend.domain.DocumentRecord;
import com.veridoc.backend.domain.DocumentStatus;
import com.veridoc.backend.dto.DocumentResponse;
import com.veridoc.backend.dto.UploadUrlRequest;
import com.veridoc.backend.dto.UploadUrlResponse;
import com.veridoc.backend.exception.DocumentNotFoundException;
import com.veridoc.backend.exception.InvalidDocumentStateException;
import com.veridoc.backend.repository.DocumentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class DocumentService {

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(".pdf", ".png", ".jpg", ".jpeg");

    private final DocumentRepository documentRepository;
    private final S3Service s3Service;

    public UploadUrlResponse createUploadUrl(UploadUrlRequest request) {
        validateFileExtension(request.fileName());

        String documentId = UUID.randomUUID().toString();
        String rawS3Key = s3Service.buildRawKey(documentId, request.fileName());
        Instant now = Instant.now();

        DocumentRecord record = DocumentRecord.builder()
                .documentId(documentId)
                .fileName(request.fileName())
                .contentType(request.contentType())
                .rawS3Key(rawS3Key)
                .status(DocumentStatus.PENDING)
                .discrepancies(Collections.emptyList())
                .createdAt(now)
                .updatedAt(now)
                .build();

        documentRepository.save(record);

        String uploadUrl = s3Service.generatePresignedUploadUrl(rawS3Key, request.contentType());
        log.info("Documento {} creado en estado PENDING con s3Key={}", documentId, rawS3Key);

        return new UploadUrlResponse(documentId, uploadUrl, rawS3Key);
    }

    public List<DocumentResponse> listDocuments(DocumentStatus status) {
        return documentRepository.findAll(status).stream()
                .map(record -> DocumentResponse.fromRecord(record, null))
                .toList();
    }

    public DocumentResponse getDocument(String documentId) {
        DocumentRecord record = documentRepository.findById(documentId)
                .orElseThrow(() -> new DocumentNotFoundException(documentId));

        String keyToPreview = (record.getArchiveS3Key() != null && !record.getArchiveS3Key().isBlank())
                ? record.getArchiveS3Key()
                : record.getRawS3Key();

        String previewUrl = s3Service.generatePresignedDownloadUrl(keyToPreview);
        return DocumentResponse.fromRecord(record, previewUrl);
    }

    public DocumentResponse approveDocument(String documentId) {
        DocumentRecord record = documentRepository.findById(documentId)
                .orElseThrow(() -> new DocumentNotFoundException(documentId));

        if (record.getStatus() != DocumentStatus.NEEDS_MANUAL_REVIEW) {
            throw new InvalidDocumentStateException(
                    "Solo se pueden aprobar documentos en estado NEEDS_MANUAL_REVIEW. Estado actual: " + record.getStatus()
            );
        }

        record.setStatus(DocumentStatus.VALIDATED);
        record.setUpdatedAt(Instant.now());
        documentRepository.save(record);

        log.info("Documento {} aprobado manualmente -> VALIDATED", documentId);
        return DocumentResponse.fromRecord(record, null);
    }

    public void deleteDocument(String documentId) {
        DocumentRecord record = documentRepository.findById(documentId)
                .orElseThrow(() -> new DocumentNotFoundException(documentId));

        s3Service.deleteObjectIfExists(record.getRawS3Key());
        s3Service.deleteObjectIfExists(record.getArchiveS3Key());
        documentRepository.deleteById(documentId);

        log.info("Documento {} eliminado de S3 y DynamoDB", documentId);
    }

    private void validateFileExtension(String fileName) {
        String lower = fileName.trim().toLowerCase(Locale.ROOT);
        boolean allowed = ALLOWED_EXTENSIONS.stream().anyMatch(lower::endsWith);
        if (!allowed) {
            throw new IllegalArgumentException(
                    "Extensión de archivo no soportada para '" + fileName + "'. Permitidas: " + ALLOWED_EXTENSIONS
            );
        }
    }
}
