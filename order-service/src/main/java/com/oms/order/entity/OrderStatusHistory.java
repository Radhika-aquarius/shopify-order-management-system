package com.oms.order.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "order_status_history")
public class OrderStatusHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long orderId;

    @Column(nullable = false)
    private String dimension; // ORDER | PAYMENT | FULFILLMENT

    private String fromStatus;
    private String toStatus;
    private String reason;

    @Column(nullable = false)
    private Instant changedAt = Instant.now();

    public OrderStatusHistory() {}
    public OrderStatusHistory(Long orderId, String dimension, String from, String to, String reason) {
        this.orderId = orderId;
        this.dimension = dimension;
        this.fromStatus = from;
        this.toStatus = to;
        this.reason = reason;
    }

    public Long getId() { return id; }
    public Long getOrderId() { return orderId; }
    public String getDimension() { return dimension; }
    public String getFromStatus() { return fromStatus; }
    public String getToStatus() { return toStatus; }
    public String getReason() { return reason; }
    public Instant getChangedAt() { return changedAt; }
}
