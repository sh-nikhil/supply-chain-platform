package com.supplychain.transaction.api.dto;

import com.supplychain.transaction.api.validation.ValidTransaction;
import com.supplychain.transaction.domain.TransactionType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * What the client sends (the API contract). Deliberately separate from the Transaction entity:
 * the client can't set id, status, version or timestamps, and DB changes don't break the API.
 *
 * Field-level rules sit on each field; rules spanning several fields live in @ValidTransaction.
 */
@ValidTransaction
public record CreateTransactionRequest(

        @NotNull(message = "type is required")
        TransactionType type,

        @NotBlank(message = "referenceId is required")
        @Size(max = 64, message = "referenceId must be at most 64 characters")
        String referenceId,

        @NotBlank(message = "sku is required")
        @Pattern(regexp = "^SKU-\\d{3,20}$", message = "sku must look like SKU-12345")
        String sku,

        @NotNull(message = "quantity is required")   // Integer, not int: a missing field becomes null (an error), not a silent 0
        Integer quantity,

        @DecimalMin(value = "0.01", message = "unitPrice must be at least 0.01")
        @Digits(integer = 10, fraction = 2, message = "unitPrice allows at most 2 decimal places")
        BigDecimal unitPrice,

        @Pattern(regexp = "^[A-Z]{3}$", message = "currency must be a 3-letter ISO code like USD")
        String currency,

        @NotBlank(message = "warehouseCode is required")
        @Pattern(regexp = "^WH-[A-Z]{3}-\\d{2}$", message = "warehouseCode must look like WH-BOS-01")
        String warehouseCode
) {
}
