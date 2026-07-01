package com.oms.order.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.oms.order.entity.*;
import com.oms.order.repository.*;
import com.oms.order.statemachine.OrderStateMachine;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;

@Service
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    private final OrderRepository orders;
    private final InboxEventRepository inbox;
    private final OutboxEventRepository outbox;
    private final OrderStatusHistoryRepository history;
    private final OrderStateMachine stateMachine;
    private final ObjectMapper mapper;
    private final ApplicationEventPublisher events;

    public OrderService(OrderRepository orders, InboxEventRepository inbox,
                        OutboxEventRepository outbox, OrderStatusHistoryRepository history,
                        OrderStateMachine stateMachine,
                        ObjectMapper mapper, ApplicationEventPublisher events) {
        this.orders = orders;
        this.inbox = inbox;
        this.outbox = outbox;
        this.history = history;
        this.stateMachine = stateMachine;
        this.mapper = mapper;
        this.events = events;
    }

    /** Marker event so the saga starts only AFTER the order tx commits. */
    public record OrderIngested(Long orderId) {}

    /**
     * Ingest a Shopify orders/create (or orders/paid) webhook. Idempotent on the Shopify
     * webhook id (inbox). Persists order + inbox + outbox atomically; the fulfillment saga
     * is kicked off after commit so it never sees an uncommitted order.
     */
    @Transactional
    public void ingestShopifyOrder(byte[] rawBody, String webhookId, String topic) {
        // Durable idempotency: short-circuit if we've already accepted this delivery.
        if (inbox.existsBySourceAndEventId("SHOPIFY", webhookId)) {
            log.info("Duplicate Shopify webhook {} ignored (inbox hit)", webhookId);
            return;
        }

        JsonNode root;
        try {
            root = mapper.readTree(rawBody);
        } catch (Exception e) {
            throw new IllegalArgumentException("Malformed Shopify payload", e);
        }

        String shopifyOrderId = root.path("id").asText();
        // Second-line idempotency: same order re-delivered under a new webhook id.
        Order order = orders.findByShopifyOrderId(shopifyOrderId).orElse(null);
        boolean isNew = order == null;
        if (isNew) {
            order = new Order();
            order.setShopifyOrderId(shopifyOrderId);
            order.setOrderNumber(root.path("name").asText("#" + shopifyOrderId));
            order.setCustomerEmail(root.path("email").asText("unknown@unknown"));
            order.setTotalAmount(new BigDecimal(root.path("total_price").asText("0")));
            order.setCurrency(root.path("currency").asText("INR"));
            for (JsonNode li : root.path("line_items")) {
                OrderItem item = new OrderItem();
                item.setSku(li.path("sku").asText("UNKNOWN-SKU"));
                item.setTitle(li.path("title").asText("item"));
                item.setQuantity(li.path("quantity").asInt(1));
                item.setUnitPrice(new BigDecimal(li.path("price").asText("0")));
                order.addItem(item);
            }
        }

        // Payment status comes from Shopify (source of truth).
        applyPaymentStatus(order, root.path("financial_status").asText("pending"));

        orders.save(order);
        inbox.save(new InboxEvent("SHOPIFY", webhookId, topic));

        if (isNew) {
            history.save(new OrderStatusHistory(order.getId(), "ORDER", null,
                    OrderStatus.CREATED.name(), "shopify webhook " + topic));
            enqueueOutbox(order, "order-created", "order-created");
            // Defer the saga to after-commit (handled by OrderIngestedListener).
            events.publishEvent(new OrderIngested(order.getId()));
        }
    }

    private void applyPaymentStatus(Order order, String financialStatus) {
        PaymentStatus mapped = switch (financialStatus) {
            case "paid" -> PaymentStatus.PAID;
            case "partially_refunded" -> PaymentStatus.PARTIALLY_REFUNDED;
            case "refunded" -> PaymentStatus.REFUNDED;
            case "voided" -> PaymentStatus.FAILED;
            default -> PaymentStatus.PENDING;
        };
        if (order.getPaymentStatus() != mapped) {
            PaymentStatus prev = order.getPaymentStatus();
            order.setPaymentStatus(mapped);
            if (order.getId() != null) {
                history.save(new OrderStatusHistory(order.getId(), "PAYMENT",
                        prev.name(), mapped.name(), "shopify financial_status"));
            }
        }
    }

    @Transactional
    public Order changeOrderStatus(Long orderId, OrderStatus to, String reason) {
        Order order = orders.findById(orderId)
                .orElseThrow(() -> new IllegalArgumentException("Order not found: " + orderId));
        OrderStatus from = order.getOrderStatus();
        stateMachine.assertTransition(from, to);
        order.setOrderStatus(to);
        orders.save(order);
        history.save(new OrderStatusHistory(orderId, "ORDER", from.name(), to.name(), reason));
        if (to == OrderStatus.CANCELLED) {
            enqueueOutbox(order, "order-cancelled", "order-cancelled");
        }
        return order;
    }

    public void enqueueOutbox(Order order, String eventType, String topic) {
        try {
            String payload = mapper.writeValueAsString(new OrderEventPayload(
                    order.getId(), order.getShopifyOrderId(), order.getOrderNumber(),
                    order.getCustomerEmail(), order.getTotalAmount(), order.getCurrency()));
            outbox.save(new OutboxEvent("ORDER", String.valueOf(order.getId()),
                    eventType, topic, payload));
        } catch (Exception e) {
            throw new IllegalStateException("Failed to serialize outbox payload", e);
        }
    }

    public record OrderEventPayload(Long orderId, String shopifyOrderId, String orderNumber,
                                    String customerEmail, BigDecimal totalAmount, String currency) {}
}
