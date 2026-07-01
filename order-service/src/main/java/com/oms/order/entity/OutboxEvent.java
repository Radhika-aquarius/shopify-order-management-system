package com.oms.order.entity;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * Transactional outbox. Written in the same DB transaction as the state change; a scheduler
 * relays PENDING rows to Kafka and marks them SENT. Guarantees at-least-once publication
 * without a distributed transaction between the DB and the broker.
 */
@Entity
@Table(name = "outbox_events")
public class OutboxEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String aggregateType; // ORDER

    @Column(nullable = false)
    private String aggregateId;

    @Column(nullable = false)
    private String eventType; // order-created, order-cancelled, ...

    @Column(nullable = false)
    private String topic;

    @Lob
    @Column(nullable = false)
    private String payload; // JSON

    @Column(nullable = false)
    private String status = "PENDING"; // PENDING | SENT | FAILED

    @Column(nullable = false)
    private int attempts = 0;

    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    private Instant sentAt;

    public OutboxEvent() {}
    public OutboxEvent(String aggregateType, String aggregateId, String eventType,
                       String topic, String payload) {
        this.aggregateType = aggregateType;
        this.aggregateId = aggregateId;
        this.eventType = eventType;
        this.topic = topic;
        this.payload = payload;
    }

    public Long getId() { return id; }
    public String getAggregateType() { return aggregateType; }
    public String getAggregateId() { return aggregateId; }
    public String getEventType() { return eventType; }
    public String getTopic() { return topic; }
    public String getPayload() { return payload; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public int getAttempts() { return attempts; }
    public void setAttempts(int attempts) { this.attempts = attempts; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getSentAt() { return sentAt; }
    public void setSentAt(Instant sentAt) { this.sentAt = sentAt; }
}
