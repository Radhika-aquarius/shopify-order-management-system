package com.oms.order.entity;

/** Mirrors Shopify-owned payment state. Shopify is the source of truth here. */
public enum PaymentStatus {
    PENDING,
    PAID,
    PARTIALLY_REFUNDED,
    REFUNDED,
    FAILED
}
