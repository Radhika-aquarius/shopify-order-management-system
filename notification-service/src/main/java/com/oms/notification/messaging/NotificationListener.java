package com.oms.notification.messaging;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.oms.notification.channel.NotificationChannel;
import com.oms.notification.service.NotificationDispatcher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class NotificationListener {

    private static final Logger log = LoggerFactory.getLogger(NotificationListener.class);

    private final NotificationDispatcher dispatcher;
    private final ObjectMapper mapper;

    public NotificationListener(NotificationDispatcher dispatcher, ObjectMapper mapper) {
        this.dispatcher = dispatcher;
        this.mapper = mapper;
    }

    @KafkaListener(topics = "notification-requested", groupId = "notification-service")
    public void onNotificationRequested(String message) throws Exception {
        JsonNode node = mapper.readTree(message);
        String email = node.path("customerEmail").asText("unknown@unknown");
        String orderNumber = node.path("orderNumber").asText("?");
        // Default to email here; a richer payload would specify channel + template.
        dispatcher.dispatch(NotificationChannel.Type.EMAIL, email,
                "Update on your order " + orderNumber);
    }

    @KafkaListener(topics = "order-created", groupId = "notification-service")
    public void onOrderCreated(String message) throws Exception {
        JsonNode node = mapper.readTree(message);
        String email = node.path("customerEmail").asText("unknown@unknown");
        String orderNumber = node.path("orderNumber").asText("?");
        dispatcher.dispatch(NotificationChannel.Type.EMAIL, email,
                "Order " + orderNumber + " received. Thank you!");
    }
}
