package com.oms.analytics.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * Denormalized read-model row. Analytics owns its own store and is fed asynchronously from
 * order events (CQRS-style) so reporting queries never touch the transactional order DB.
 */
@Entity
@Table(name = "sales_records",
        uniqueConstraints = @UniqueConstraint(columnNames = "shopify_order_id"))
public class SalesRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "shopify_order_id", nullable = false, unique = true)
    private String shopifyOrderId;

    @Column(nullable = false)
    private String orderNumber;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(nullable = false)
    private Instant occurredAt = Instant.now();

    public SalesRecord() {}
    public SalesRecord(String shopifyOrderId, String orderNumber, BigDecimal amount, String currency) {
        this.shopifyOrderId = shopifyOrderId;
        this.orderNumber = orderNumber;
        this.amount = amount;
        this.currency = currency;
    }

    public Long getId() { return id; }
    public String getShopifyOrderId() { return shopifyOrderId; }
    public String getOrderNumber() { return orderNumber; }
    public BigDecimal getAmount() { return amount; }
    public String getCurrency() { return currency; }
    public Instant getOccurredAt() { return occurredAt; }
}
