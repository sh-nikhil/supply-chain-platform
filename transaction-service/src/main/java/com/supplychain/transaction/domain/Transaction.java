package com.supplychain.transaction.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * JPA entity mapped to the "transactions" table (schema owned by Flyway V1).
 * No public setters: state changes go through intention-revealing methods
 * (markProcessed / markFailed), so invalid states are hard to create.
 */
@Entity
@Table(name = "transactions")
public class Transaction {

    @Id
    private UUID id;

    @Column(name = "idempotency_key", nullable = false, updatable = false, length = 100)
    private String idempotencyKey;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "request_hash", length = 64, updatable = false)
    private String requestHash;            // SHA-256 of the original request body (hex)

    @Enumerated(EnumType.STRING)           // store "SHIPMENT", not 1; ordinals break if the enum is reordered
    @Column(nullable = false, updatable = false, length = 30)
    private TransactionType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TransactionStatus status;

    @Column(name = "reference_id", nullable = false, updatable = false, length = 64)
    private String referenceId;

    @Column(nullable = false, updatable = false, length = 32)
    private String sku;

    @Column(nullable = false, updatable = false)
    private int quantity;

    @Column(name = "unit_price", precision = 12, scale = 2, updatable = false)
    private BigDecimal unitPrice;          // BigDecimal for money, never double

    @JdbcTypeCode(SqlTypes.CHAR)           // column is CHAR(3), not VARCHAR; needed for ddl-auto=validate
    @Column(length = 3, updatable = false)
    private String currency;

    @Column(name = "warehouse_code", nullable = false, updatable = false, length = 20)
    private String warehouseCode;

    @Column(name = "failure_reason", length = 500)
    private String failureReason;

    @Version                               // optimistic locking: UPDATE ... WHERE id=? AND version=?
    @Column(nullable = false)
    private Long version;                  // wrapper, not long: null = "new entity" -> Spring Data calls persist(), not merge()

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    /** Required by JPA (Hibernate creates instances via reflection). Not for application code. */
    protected Transaction() {
    }

    private Transaction(String idempotencyKey, String requestHash, TransactionType type, String referenceId,
                        String sku, int quantity, BigDecimal unitPrice, String currency, String warehouseCode) {
        this.id = UUID.randomUUID();
        this.idempotencyKey = idempotencyKey;
        this.requestHash = requestHash;
        this.type = type;
        this.status = TransactionStatus.RECEIVED;
        this.referenceId = referenceId;
        this.sku = sku;
        this.quantity = quantity;
        this.unitPrice = unitPrice;
        this.currency = currency;
        this.warehouseCode = warehouseCode;
    }

    /** Factory method: every new transaction starts in RECEIVED. */
    public static Transaction received(String idempotencyKey, String requestHash, TransactionType type,
                                       String referenceId, String sku, int quantity, BigDecimal unitPrice,
                                       String currency, String warehouseCode) {
        return new Transaction(idempotencyKey, requestHash, type, referenceId, sku, quantity, unitPrice,
                currency, warehouseCode);
    }

    /** True if a retried request carries the same body as the one that created this transaction. */
    public boolean matchesRequestHash(String hash) {
        return requestHash != null && requestHash.equals(hash);
    }

    public void markProcessed() {
        this.status = TransactionStatus.PROCESSED;
        this.failureReason = null;
    }

    public void markFailed(String reason) {
        this.status = TransactionStatus.FAILED;
        this.failureReason = reason;
    }

    // --- getters ---
    public UUID getId() { return id; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public TransactionType getType() { return type; }
    public TransactionStatus getStatus() { return status; }
    public String getReferenceId() { return referenceId; }
    public String getSku() { return sku; }
    public int getQuantity() { return quantity; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public String getCurrency() { return currency; }
    public String getWarehouseCode() { return warehouseCode; }
    public String getFailureReason() { return failureReason; }
    public Long getVersion() { return version; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }

    // Identity = primary key. Safe because the id is assigned in the constructor, before persisting.
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Transaction other)) return false;
        return id != null && id.equals(other.id);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }
}
