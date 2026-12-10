package com.supplychain.transaction.domain;

/** Kind of supply chain transaction. Each type is validated against a different upstream source. */
public enum TransactionType {
    PURCHASE_ORDER,        // -> Supplier system
    SHIPMENT,              // -> Carrier system
    INVENTORY_ADJUSTMENT   // -> Warehouse system
}
