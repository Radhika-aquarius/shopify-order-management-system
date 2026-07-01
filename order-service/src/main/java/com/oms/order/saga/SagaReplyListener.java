package com.oms.order.saga;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Consumes inventory replies and advances the saga. Handlers are idempotent because saga
 * steps re-check current state before transitioning.
 */
@Component
public class SagaReplyListener {

    private static final Logger log = LoggerFactory.getLogger(SagaReplyListener.class);

    private final FulfillmentSaga saga;
    private final ObjectMapper mapper;

    public SagaReplyListener(FulfillmentSaga saga, ObjectMapper mapper) {
        this.saga = saga;
        this.mapper = mapper;
    }

    @KafkaListener(topics = "inventory-reserved", groupId = "order-service")
    public void onReserved(String message) throws Exception {
        JsonNode node = mapper.readTree(message);
        Long orderId = node.path("orderId").asLong();
        log.info("inventory-reserved received for order {}", orderId);
        saga.onAllocated(orderId);
    }

    @KafkaListener(topics = "inventory-failed", groupId = "order-service")
    public void onFailed(String message) throws Exception {
        JsonNode node = mapper.readTree(message);
        Long orderId = node.path("orderId").asLong();
        String reason = node.path("reason").asText("unknown");
        log.info("inventory-failed received for order {}: {}", orderId, reason);
        saga.onAllocationFailed(orderId, reason);
    }
}
