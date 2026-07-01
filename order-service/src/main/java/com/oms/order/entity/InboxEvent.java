package com.oms.order.entity;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * Durable webhook idempotency (inbox pattern). The unique key is the provider event id
 * (Shopify's X-Shopify-Webhook-Id / Shiprocket's event id). Inserted in the SAME
 * transaction that persists the order, so a duplicate webhook hits the unique constraint
 * and is rejected even if Redis evicted the fast-path key or the pod restarted.
 */
@Entity
@Table(name = "inbox_events",
        uniqueConstraints = @UniqueConstraint(columnNames = {"source", "event_id"}))
public class InboxEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String source; // SHOPIFY | SHIPROCKET

    @Column(name = "event_id", nullable = false)
    private String eventId;

    @Column(nullable = false)
    private String topic;

    @Column(nullable = false)
    private Instant receivedAt = Instant.now();

    public InboxEvent() {}
    public InboxEvent(String source, String eventId, String topic) {
        this.source = source;
        this.eventId = eventId;
        this.topic = topic;
    }

    public Long getId() { return id; }
    public String getSource() { return source; }
    public String getEventId() { return eventId; }
    public String getTopic() { return topic; }
    public Instant getReceivedAt() { return receivedAt; }
}
