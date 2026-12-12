package com.veridoc.backend.domain;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbBean;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbPartitionKey;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collections;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@DynamoDbBean
public class DocumentRecord {

    private String documentId;
    private String fileName;
    private String contentType;
    private String rawS3Key;
    private String archiveS3Key;
    private DocumentStatus status;
    private String executionArn;
    private InvoiceDataBean invoiceData;
    private List<String> discrepancies;
    private String errorMessage;
    private Instant createdAt;
    private Instant updatedAt;

    @DynamoDbPartitionKey
    public String getDocumentId() {
        return documentId;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @DynamoDbBean
    public static class InvoiceDataBean {
        private String invoiceNumber;
        private String issueDate;
        private String currency;
        private String supplierName;
        private String supplierTaxId;
        private List<LineItemBean> items;
        private BigDecimal subtotal;
        private BigDecimal taxAmount;
        private BigDecimal totalAmount;

        public static InvoiceDataBean fromRecord(InvoiceData data) {
            if (data == null) {
                return null;
            }
            List<LineItemBean> itemBeans = data.items() == null
                    ? Collections.emptyList()
                    : data.items().stream().map(LineItemBean::fromRecord).toList();

            return InvoiceDataBean.builder()
                    .invoiceNumber(data.invoiceNumber())
                    .issueDate(data.issueDate())
                    .currency(data.currency())
                    .supplierName(data.supplierName())
                    .supplierTaxId(data.supplierTaxId())
                    .items(itemBeans)
                    .subtotal(data.subtotal())
                    .taxAmount(data.taxAmount())
                    .totalAmount(data.totalAmount())
                    .build();
        }

        public InvoiceData toRecord() {
            List<LineItem> itemRecords = items == null
                    ? Collections.emptyList()
                    : items.stream().map(LineItemBean::toRecord).toList();

            return new InvoiceData(
                    invoiceNumber,
                    issueDate,
                    currency,
                    supplierName,
                    supplierTaxId,
                    itemRecords,
                    subtotal,
                    taxAmount,
                    totalAmount
            );
        }
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @DynamoDbBean
    public static class LineItemBean {
        private String description;
        private BigDecimal quantity;
        private BigDecimal unitPrice;
        private BigDecimal lineTotal;

        public static LineItemBean fromRecord(LineItem item) {
            if (item == null) {
                return null;
            }
            return LineItemBean.builder()
                    .description(item.description())
                    .quantity(item.quantity())
                    .unitPrice(item.unitPrice())
                    .lineTotal(item.lineTotal())
                    .build();
        }

        public LineItem toRecord() {
            return new LineItem(description, quantity, unitPrice, lineTotal);
        }
    }
}
