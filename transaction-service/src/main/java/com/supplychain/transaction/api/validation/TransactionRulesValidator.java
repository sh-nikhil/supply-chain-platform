package com.supplychain.transaction.api.validation;

import com.supplychain.transaction.api.dto.CreateTransactionRequest;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

/**
 * Business rules per transaction type:
 *  - PURCHASE_ORDER:        quantity > 0, unitPrice and currency required
 *  - SHIPMENT:              quantity > 0, no unitPrice/currency
 *  - INVENTORY_ADJUSTMENT:  quantity != 0 (negative = stock written off), no unitPrice/currency
 *
 * Errors are attached to the specific field (quantity / unitPrice / currency)
 * so the client gets "quantity: must be positive" instead of a vague object-level error.
 */
public class TransactionRulesValidator implements ConstraintValidator<ValidTransaction, CreateTransactionRequest> {

    @Override
    public boolean isValid(CreateTransactionRequest req, ConstraintValidatorContext ctx) {
        // Missing type or quantity is already reported by @NotNull; don't double-report.
        if (req == null || req.type() == null || req.quantity() == null) {
            return true;
        }

        ctx.disableDefaultConstraintViolation();   // suppress the generic "invalid transaction" message
        boolean valid = true;

        switch (req.type()) {
            case PURCHASE_ORDER -> {
                valid &= requirePositiveQuantity(req, ctx);
                if (req.unitPrice() == null) {
                    valid = fail(ctx, "unitPrice", "unitPrice is required for PURCHASE_ORDER");
                }
                if (req.currency() == null) {
                    valid = fail(ctx, "currency", "currency is required for PURCHASE_ORDER");
                }
            }
            case SHIPMENT -> {
                valid &= requirePositiveQuantity(req, ctx);
                valid &= rejectPricing(req, ctx);
            }
            case INVENTORY_ADJUSTMENT -> {
                if (req.quantity() == 0) {
                    valid = fail(ctx, "quantity", "quantity must not be 0 for INVENTORY_ADJUSTMENT");
                }
                valid &= rejectPricing(req, ctx);
            }
        }
        return valid;
    }

    private boolean requirePositiveQuantity(CreateTransactionRequest req, ConstraintValidatorContext ctx) {
        if (req.quantity() <= 0) {
            return fail(ctx, "quantity", "quantity must be positive for " + req.type());
        }
        return true;
    }

        /** Price fields only make sense for purchase orders; reject them on other types. */
    private boolean rejectPricing(CreateTransactionRequest req, ConstraintValidatorContext ctx) {
        boolean ok = true;
        if (req.unitPrice() != null) {
            ok = fail(ctx, "unitPrice", "unitPrice is only allowed for PURCHASE_ORDER");
        }
        if (req.currency() != null) {
            ok = fail(ctx, "currency", "currency is only allowed for PURCHASE_ORDER");
        }
        return ok;
    }

    /** Adds an error message attached to one field, and returns false. */
    private boolean fail(ConstraintValidatorContext ctx, String field, String message) {
        ctx.buildConstraintViolationWithTemplate(message)
                .addPropertyNode(field)
                .addConstraintViolation();
        return false;
    }
}
