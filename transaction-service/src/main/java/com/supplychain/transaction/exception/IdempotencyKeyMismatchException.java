package com.supplychain.transaction.exception;

/** The Idempotency-Key was already used for a request with a different body. Mapped to HTTP 422. */
public class IdempotencyKeyMismatchException extends RuntimeException {

    public IdempotencyKeyMismatchException(String idempotencyKey) {
        super("Idempotency-Key '" + idempotencyKey + "' was already used with a different request body");
    }
}
