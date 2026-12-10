package com.supplychain.transaction.exception;

import java.util.UUID;

/** Thrown when a transaction id doesn't exist. Mapped to HTTP 404 by the global exception handler (step 2f). */
public class TransactionNotFoundException extends RuntimeException {

    public TransactionNotFoundException(UUID id) {
        super("Transaction " + id + " not found");
    }
}
