package com.oms.order.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class KafkaConfig {

    @Bean NewTopic orderCreated() { return TopicBuilder.name("order-created").partitions(3).replicas(1).build(); }
    @Bean NewTopic orderCancelled() { return TopicBuilder.name("order-cancelled").partitions(3).replicas(1).build(); }
    @Bean NewTopic inventoryReserveRequested() { return TopicBuilder.name("inventory-reserve-requested").partitions(3).replicas(1).build(); }
    @Bean NewTopic inventoryReserved() { return TopicBuilder.name("inventory-reserved").partitions(3).replicas(1).build(); }
    @Bean NewTopic inventoryFailed() { return TopicBuilder.name("inventory-failed").partitions(3).replicas(1).build(); }
    @Bean NewTopic notificationRequested() { return TopicBuilder.name("notification-requested").partitions(3).replicas(1).build(); }
}
