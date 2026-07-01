package com.oms.analytics.messaging;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.oms.analytics.entity.SalesRecord;
import com.oms.analytics.repository.SalesRecordRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Component
public class SalesEventListener {

    private static final Logger log = LoggerFactory.getLogger(SalesEventListener.class);

    private final SalesRecordRepository repo;
    private final ObjectMapper mapper;

    public SalesEventListener(SalesRecordRepository repo, ObjectMapper mapper) {
        this.repo = repo;
        this.mapper = mapper;
    }

    @KafkaListener(topics = "order-created", groupId = "analytics-service")
    @Transactional
    public void onOrderCreated(String message) throws Exception {
        JsonNode node = mapper.readTree(message);
        String shopifyOrderId = node.path("shopifyOrderId").asText();
        if (shopifyOrderId.isBlank() || repo.existsByShopifyOrderId(shopifyOrderId)) {
            return; // idempotent ingest
        }
        repo.save(new SalesRecord(
                shopifyOrderId,
                node.path("orderNumber").asText("?"),
                new BigDecimal(node.path("totalAmount").asText("0")),
                node.path("currency").asText("INR")));
        log.info("Recorded sale for order {}", shopifyOrderId);
    }
}
