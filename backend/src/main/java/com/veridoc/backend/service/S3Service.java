package com.veridoc.backend.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;

import java.time.Duration;

@Slf4j
@Service
@RequiredArgsConstructor
public class S3Service {

    private final S3Client s3Client;
    private final S3Presigner s3Presigner;

    @Value("${veridoc.s3.bucket:veridoc-documents-local}")
    private String bucketName;

    @Value("${veridoc.s3.raw-prefix:raw/}")
    private String rawPrefix;

    @Value("${veridoc.s3.archive-prefix:archive/}")
    private String archivePrefix;

    @Value("${veridoc.s3.presigned-url-expiration-minutes:15}")
    private long expirationMinutes;

    public String buildRawKey(String documentId, String fileName) {
        return rawPrefix + documentId + "/" + sanitizeFileName(fileName);
    }

    public String buildArchiveKey(String documentId, String fileName) {
        return archivePrefix + documentId + "/" + sanitizeFileName(fileName);
    }

    public String generatePresignedUploadUrl(String s3Key, String contentType) {
        PutObjectRequest putRequest = PutObjectRequest.builder()
                .bucket(bucketName)
                .key(s3Key)
                .contentType(contentType)
                .build();

        PutObjectPresignRequest presignRequest = PutObjectPresignRequest.builder()
                .signatureDuration(Duration.ofMinutes(expirationMinutes))
                .putObjectRequest(putRequest)
                .build();

        return s3Presigner.presignPutObject(presignRequest).url().toString();
    }

    public String generatePresignedDownloadUrl(String s3Key) {
        if (s3Key == null || s3Key.isBlank()) {
            return null;
        }

        GetObjectRequest getRequest = GetObjectRequest.builder()
                .bucket(bucketName)
                .key(s3Key)
                .build();

        GetObjectPresignRequest presignRequest = GetObjectPresignRequest.builder()
                .signatureDuration(Duration.ofMinutes(expirationMinutes))
                .getObjectRequest(getRequest)
                .build();

        return s3Presigner.presignGetObject(presignRequest).url().toString();
    }

    public void deleteObjectIfExists(String s3Key) {
        if (s3Key == null || s3Key.isBlank()) {
            return;
        }

        log.info("Eliminando objeto S3 s3://{}/{}", bucketName, s3Key);
        s3Client.deleteObject(DeleteObjectRequest.builder()
                .bucket(bucketName)
                .key(s3Key)
                .build());
    }

    private String sanitizeFileName(String fileName) {
        // Evita path traversal (../) y espacios problemáticos en claves S3
        String baseName = fileName.replace("\\", "/");
        int lastSlash = baseName.lastIndexOf('/');
        if (lastSlash >= 0) {
            baseName = baseName.substring(lastSlash + 1);
        }
        return baseName.replaceAll("[^a-zA-Z0-9._-]", "_");
    }
}
