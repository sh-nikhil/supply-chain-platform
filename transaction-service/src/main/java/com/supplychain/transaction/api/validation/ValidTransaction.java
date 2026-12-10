package com.supplychain.transaction.api.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Custom class-level constraint for rules that depend on more than one field
 * (e.g. "unitPrice is required only when type is PURCHASE_ORDER").
 * The logic lives in TransactionRulesValidator.
 */
@Documented
@Constraint(validatedBy = TransactionRulesValidator.class)
@Target(ElementType.TYPE)               // goes on the class/record, not on a field
@Retention(RetentionPolicy.RUNTIME)     // must survive to runtime so the validator can see it
public @interface ValidTransaction {

    String message() default "invalid transaction";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
