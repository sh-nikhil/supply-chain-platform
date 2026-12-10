package com.supplychain.transaction.domain;

/**
 * Lifecycle: RECEIVED (saved by the API) -> PROCESSED or FAILED (set by the async Lambda).
 * Note: Spring also has org.springframework.transaction.TransactionStatus; import this one.
 */
public enum TransactionStatus {
    RECEIVED,
    PROCESSED,
    FAILED
}
