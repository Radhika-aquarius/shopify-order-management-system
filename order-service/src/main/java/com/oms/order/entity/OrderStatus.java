package com.oms.order.entity;

/** Lifecycle/fulfillment-journey status. Kept separate from payment status on purpose. */
public enum OrderStatus {
    CREATED,
    PROCESSING,
    PARTIALLY_SHIPPED,
    SHIPPED,
    DELIVERED,
    ON_HOLD,
    CANCELLED,
    RTO // Return To Origin (Shiprocket)
}
