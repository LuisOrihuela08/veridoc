package com.veridoc.backend.repository;

import com.veridoc.backend.domain.DocumentRecord;
import com.veridoc.backend.domain.DocumentStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;
import software.amazon.awssdk.enhanced.dynamodb.Key;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class DocumentRepository {

    private final DynamoDbTable<DocumentRecord> documentTable;

    public DocumentRecord save(DocumentRecord record) {
        documentTable.putItem(record);
        return record;
    }

    public Optional<DocumentRecord> findById(String documentId) {
        Key key = Key.builder().partitionValue(documentId).build();
        return Optional.ofNullable(documentTable.getItem(key));
    }

    public List<DocumentRecord> findAll(DocumentStatus statusFilter) {
        return documentTable.scan()
                .items()
                .stream()
                .filter(doc -> statusFilter == null || doc.getStatus() == statusFilter)
                .sorted(Comparator.comparing(
                        DocumentRecord::getCreatedAt,
                        Comparator.nullsLast(Comparator.reverseOrder())
                ))
                .toList();
    }

    public void deleteById(String documentId) {
        Key key = Key.builder().partitionValue(documentId).build();
        documentTable.deleteItem(key);
    }
}
