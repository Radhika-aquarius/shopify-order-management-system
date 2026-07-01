package com.oms.order.webhook;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.oms.order.entity.Order;
import com.oms.order.entity.OrderStatus;
import com.oms.order.repository.InboxEventRepository;
import com.oms.order.entity.InboxEvent;
import com.oms.order.repository.OrderRepository;
import com.oms.order.service.OrderService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

/**
 * Inbound Shiprocket shipment-status webhook. This closes the loop the original design was
 * missing: shipment/RTO/delivered transitions originate here. Shiprocket signs with an
 * x-api-key / token header -- validate it the same way Shopify HMAC is validated (left as a
 * TODO with a header check). Idempotency reuses the same durable inbox table.
 */
@RestController
@RequestMapping("/webhooks/shiprocket")
public class ShiprocketWebhookController {

    private static final Logger log = LoggerFactory.getLogger(ShiprocketWebhookController.class);

    private final OrderRepository orders;
    private final InboxEventRepository inbox;
    private final OrderService orderService;
    private final ObjectMapper mapper;

    public ShiprocketWebhookController(OrderRepository orders, InboxEventRepository inbox,
                                       OrderService orderService, ObjectMapper mapper) {
        this.orders = orders;
        this.inbox = inbox;
        this.orderService = orderService;
        this.mapper = mapper;
    }

    @PostMapping(value = "/status", consumes = "application/json")
    @Transactional
    public ResponseEntity<Void> status(
            @RequestBody byte[] rawBody,
            @RequestHeader(value = "x-shiprocket-event-id", required = false) String eventId) {
        // TODO: validate Shiprocket signing token here before trusting the body.
        if (eventId == null || eventId.isBlank()) {
            return ResponseEntity.badRequest().build();
        }
        if (inbox.existsBySourceAndEventId("SHIPROCKET", eventId)) {
            return ResponseEntity.ok().build(); // idempotent
        }
        try {
            JsonNode node = mapper.readTree(rawBody);
            String shopifyOrderId = node.path("order_id").asText();
            String shipmentStatus = node.path("current_status").asText("").toUpperCase();
            String shipmentId = node.path("shipment_id").asText(null);

            Order order = orders.findByShopifyOrderId(shopifyOrderId).orElse(null);
            if (order == null) {
                log.warn("Shiprocket status for unknown order {}", shopifyOrderId);
                inbox.save(new InboxEvent("SHIPROCKET", eventId, "shiprocket/status"));
                return ResponseEntity.ok().build();
            }
            if (shipmentId != null) order.setShiprocketShipmentId(shipmentId);

            OrderStatus target = switch (shipmentStatus) {
                case "PICKED UP", "IN TRANSIT", "SHIPPED" -> OrderStatus.SHIPPED;
                case "DELIVERED" -> OrderStatus.DELIVERED;
                case "RTO INITIATED", "RTO DELIVERED", "RTO" -> OrderStatus.RTO;
                default -> null;
            };
            orders.save(order);
            inbox.save(new InboxEvent("SHIPROCKET", eventId, "shiprocket/status"));
            if (target != null) {
                try {
                    orderService.changeOrderStatus(order.getId(), target, "shiprocket: " + shipmentStatus);
                } catch (IllegalStateException ignored) {
                    log.info("Skipping invalid transition to {} for order {}", target, order.getId());
                }
            }
            return ResponseEntity.ok().build();
        } catch (Exception e) {
            log.error("Failed to process Shiprocket webhook", e);
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }
    }
}
