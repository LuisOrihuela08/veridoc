package com.veridoc.backend.exception;

public class DocumentNotFoundException extends RuntimeException {
    public DocumentNotFoundException(String documentId) {
        super("Documento no encontrado con ID: " + documentId);
    }
}
