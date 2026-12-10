package com.supplychain.transaction.api.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.supplychain.transaction.domain.Transaction;
import com.supplychain.transaction.domain.TransactionStatus;
import com.supplychain.transaction.domain.TransactionType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * What the API returns. Never return the entity directly:
 *  - internal fields (version, idempotencyKey) stay hidden
 *  - renaming a DB column doesn't silently change the public JSON
 *  - no lazy-loading surprises during JSON serialization
 */
@JsonInclude(JsonInclude.Include.NON_NULL)   // omit null fields, e.g. no "unitPrice" on a SHIPMENT
public record TransactionResponse(
        UUID id,
        TransactionType type,
        TransactionStatus status,
        String referenceId,
        String sku,
        int quantity,
        BigDecimal unitPrice,
        String currency,
        String warehouseCode,
        String failureReason,
        Instant createdAt,
        Instant updatedAt
) {

    /** Entity -> DTO mapping in one place. */
    public static TransactionResponse from(Transaction t) {
        return new TransactionResponse(
                t.getId(), t.getType(), t.getStatus(), t.getReferenceId(), t.getSku(), t.getQuantity(),
                t.getUnitPrice(), t.getCurrency(), t.getWarehouseCode(), t.getFailureReason(),
                t.getCreatedAt(), t.getUpdatedAt());
    }
}
