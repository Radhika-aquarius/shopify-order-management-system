package com.oms.inventory.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "inventory", uniqueConstraints = @UniqueConstraint(columnNames = "sku"))
public class Inventory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String sku;

    @Column(nullable = false)
    private int onHand;     // physically in warehouse

    @Column(nullable = false)
    private int reserved;   // allocated to orders, not yet shipped

    /** Optimistic lock -- two concurrent reservations on the same SKU can't both win. */
    @Version
    private Long version;

    public int available() { return onHand - reserved; }

    public Long getId() { return id; }
    public String getSku() { return sku; }
    public void setSku(String sku) { this.sku = sku; }
    public int getOnHand() { return onHand; }
    public void setOnHand(int onHand) { this.onHand = onHand; }
    public int getReserved() { return reserved; }
    public void setReserved(int reserved) { this.reserved = reserved; }
    public Long getVersion() { return version; }
}
