package com.oms.inventory.messaging;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.oms.inventory.service.InventoryService;
import com.oms.inventory.service.InventoryService.ReserveResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

/**
 * Saga participant. Consumes inventory-reserve-requested and replies on inventory-reserved or
 * inventory-failed. NOTE (demo simplification): the order event payload here carries order-level
 * fields but not line items, so this reserves a single demo SKU ("DEMO-SKU", qty 1). In
 * production the reserve command would carry the full line-item list and this would loop over
 * them, reserving all-or-nothing.
 */
@Component
public class InventoryCommandListener {

    private static final Logger log = LoggerFactory.getLogger(InventoryCommandListener.class);
    private static final String DEMO_SKU = "DEMO-SKU";

    private final InventoryService inventory;
    private final KafkaTemplate<String, String> kafka;
    private final ObjectMapper mapper;

    public InventoryCommandListener(InventoryService inventory,
                                    KafkaTemplate<String, String> kafka, ObjectMapper mapper) {
        this.inventory = inventory;
        this.kafka = kafka;
        this.mapper = mapper;
    }

    @KafkaListener(topics = "inventory-reserve-requested", groupId = "inventory-service")
    public void onReserveRequested(String message) throws Exception {
        JsonNode node = mapper.readTree(message);
        Long orderId = node.path("orderId").asLong();
        ReserveResult result = inventory.reserve(orderId, DEMO_SKU, 1);
        if (result.success()) {
            kafka.send("inventory-reserved", String.valueOf(orderId),
                    mapper.writeValueAsString(new Reserved(orderId, DEMO_SKU)));
            log.info("Reserved order {} -> inventory-reserved", orderId);
        } else {
            kafka.send("inventory-failed", String.valueOf(orderId),
                    mapper.writeValueAsString(new Failed(orderId, result.reason())));
            log.info("Reserve failed order {}: {} -> inventory-failed", orderId, result.reason());
        }
    }

    @KafkaListener(topics = "order-cancelled", groupId = "inventory-service")
    public void onOrderCancelled(String message) throws Exception {
        JsonNode node = mapper.readTree(message);
        Long orderId = node.path("orderId").asLong();
        inventory.release(orderId);
        log.info("Released reservations for cancelled order {}", orderId);
    }

    record Reserved(Long orderId, String sku) {}
    record Failed(Long orderId, String reason) {}
}
