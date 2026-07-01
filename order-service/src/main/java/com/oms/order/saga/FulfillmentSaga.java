package com.oms.order.saga;

import com.oms.order.entity.*;
import com.oms.order.repository.OrderRepository;
import com.oms.order.repository.OrderStatusHistoryRepository;
import com.oms.order.service.OrderService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Orchestration saga for warehouse fulfillment allocation.
 *
 * IMPORTANT SEMANTICS (corrected vs. a naive "reserve-or-cancel" saga):
 * by the time we receive a Shopify webhook the customer has ALREADY paid and Shopify has
 * ALREADY decremented sellable stock. So inventory here is fulfillment allocation against our
 * warehouse replica -- it is NOT the gate on the sale. The compensating action for an
 * allocation failure is therefore NOT "cancel the order" (the money already moved); it is
 * BACKORDER + ON_HOLD + raise an ops alert so a human decides restock vs. refund.
 *
 * Flow:
 *   start()            -> emit inventory-reserve-requested command (via outbox)
 *   onAllocated()      -> FULFILLMENT=ALLOCATED, ORDER CREATED->PROCESSING
 *   onAllocationFailed -> FULFILLMENT=BACKORDER, ORDER CREATED->ON_HOLD, notify ops
 */
@Component
public class FulfillmentSaga {

    private static final Logger log = LoggerFactory.getLogger(FulfillmentSaga.class);

    private final OrderRepository orders;
    private final OrderStatusHistoryRepository history;
    private final OrderService orderService;

    public FulfillmentSaga(OrderRepository orders, OrderStatusHistoryRepository history,
                           OrderService orderService) {
        this.orders = orders;
        this.history = history;
        this.orderService = orderService;
    }

    @Transactional
    public void start(Long orderId) {
        Order order = orders.findById(orderId).orElse(null);
        if (order == null) return;
        log.info("Saga start: requesting fulfillment allocation for order {}", orderId);
        // Command goes out through the outbox so it is published exactly with the tx.
        orderService.enqueueOutbox(order, "inventory-reserve-requested", "inventory-reserve-requested");
    }

    @Transactional
    public void onAllocated(Long orderId) {
        Order order = orders.findById(orderId).orElse(null);
        if (order == null) return;
        order.setFulfillmentStatus(FulfillmentStatus.ALLOCATED);
        history.save(new OrderStatusHistory(orderId, "FULFILLMENT",
                FulfillmentStatus.UNFULFILLED.name(), FulfillmentStatus.ALLOCATED.name(),
                "inventory allocation succeeded"));
        if (order.getOrderStatus() == OrderStatus.CREATED) {
            orderService.changeOrderStatus(orderId, OrderStatus.PROCESSING, "allocated, ready to fulfill");
        }
    }

    @Transactional
    public void onAllocationFailed(Long orderId, String reason) {
        Order order = orders.findById(orderId).orElse(null);
        if (order == null) return;
        order.setFulfillmentStatus(FulfillmentStatus.BACKORDER);
        orders.save(order);
        history.save(new OrderStatusHistory(orderId, "FULFILLMENT",
                FulfillmentStatus.UNFULFILLED.name(), FulfillmentStatus.BACKORDER.name(),
                "allocation failed: " + reason));
        if (order.getOrderStatus() == OrderStatus.CREATED) {
            orderService.changeOrderStatus(orderId, OrderStatus.ON_HOLD,
                    "backordered - ops review (paid order, do not auto-cancel)");
        }
        // Raise ops alert instead of cancelling a paid order.
        orderService.enqueueOutbox(order, "notification-requested", "notification-requested");
    }
}
