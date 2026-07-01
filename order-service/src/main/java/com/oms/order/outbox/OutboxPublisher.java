package com.oms.order.outbox;

import com.oms.order.entity.OutboxEvent;
import com.oms.order.repository.OutboxEventRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

/**
 * Polls the outbox and relays PENDING events to Kafka (at-least-once). Consumers must be
 * idempotent. A production setup would prefer Debezium CDC over polling, but a scheduled
 * relay is simple, dependency-free, and correct.
 */
@Component
public class OutboxPublisher {

    private static final Logger log = LoggerFactory.getLogger(OutboxPublisher.class);

    private final OutboxEventRepository outbox;
    private final KafkaTemplate<String, String> kafka;

    public OutboxPublisher(OutboxEventRepository outbox, KafkaTemplate<String, String> kafka) {
        this.outbox = outbox;
        this.kafka = kafka;
    }

    @Scheduled(fixedDelayString = "${outbox.relay.delay-ms:2000}")
    @Transactional
    public void relay() {
        List<OutboxEvent> batch = outbox.findTop100ByStatusOrderByCreatedAtAsc("PENDING");
        for (OutboxEvent e : batch) {
            try {
                kafka.send(e.getTopic(), e.getAggregateId(), e.getPayload()).get();
                e.setStatus("SENT");
                e.setSentAt(Instant.now());
            } catch (Exception ex) {
                e.setAttempts(e.getAttempts() + 1);
                if (e.getAttempts() >= 10) {
                    e.setStatus("FAILED");
                    log.error("Outbox event {} moved to FAILED after {} attempts",
                            e.getId(), e.getAttempts(), ex);
                } else {
                    log.warn("Outbox publish failed for {} (attempt {})", e.getId(), e.getAttempts());
                }
            }
            outbox.save(e);
        }
    }
}
