package com.oms.order.entity;

/**
 * Physical/warehouse allocation state owned by the OMS. NOTE: this is NOT the gate on the
 * sale -- Shopify already accepted payment and decremented sellable stock. ALLOCATED means
 * our warehouse replica reserved units for picking; BACKORDER means we could not and ops
 * must intervene (restock / refund), we do not auto-cancel a paid order.
 */
public enum FulfillmentStatus {
    UNFULFILLED,
    ALLOCATED,
    BACKORDER,
    PARTIALLY_FULFILLED,
    FULFILLED
}
