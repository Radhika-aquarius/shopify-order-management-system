package com.oms.inventory.service;

import com.oms.inventory.entity.Inventory;
import com.oms.inventory.entity.InventoryReservation;
import com.oms.inventory.repository.InventoryRepository;
import com.oms.inventory.repository.InventoryReservationRepository;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Retryable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.concurrent.TimeUnit;

/**
 * Reserve/release against the warehouse replica. Reservation is idempotent per (orderId, sku)
 * so a redelivered command does not double-reserve. Optimistic locking (the @Version on
 * Inventory) prevents two concurrent reservations from overselling on-hand stock; the retry
 * re-reads and re-applies on a lock clash. Cache-aside keeps a Redis copy of availability.
 */
@Service
public class InventoryService {

    private final InventoryRepository inventory;
    private final InventoryReservationRepository reservations;
    private final StringRedisTemplate redis;

    public InventoryService(InventoryRepository inventory,
                            InventoryReservationRepository reservations,
                            StringRedisTemplate redis) {
        this.inventory = inventory;
        this.reservations = reservations;
        this.redis = redis;
    }

    public record ReserveResult(boolean success, String reason) {}

    @Retryable(retryFor = OptimisticLockingFailureException.class,
            maxAttempts = 4, backoff = @Backoff(delay = 50))
    @Transactional
    public ReserveResult reserve(Long orderId, String sku, int qty) {
        if (reservations.existsByOrderIdAndSku(orderId, sku)) {
            return new ReserveResult(true, "already reserved (idempotent)");
        }
        Inventory inv = inventory.findBySku(sku).orElse(null);
        if (inv == null) {
            return new ReserveResult(false, "unknown sku: " + sku);
        }
        if (inv.available() < qty) {
            return new ReserveResult(false, "insufficient stock for " + sku
                    + " (available=" + inv.available() + ", requested=" + qty + ")");
        }
        inv.setReserved(inv.getReserved() + qty);
        inventory.save(inv); // @Version check happens here
        reservations.save(new InventoryReservation(orderId, sku, qty));
        cacheAvailability(inv);
        return new ReserveResult(true, "reserved");
    }

    @Transactional
    public void release(Long orderId) {
        for (InventoryReservation r : reservations.findByOrderId(orderId)) {
            if (!"RESERVED".equals(r.getStatus())) continue;
            inventory.findBySku(r.getSku()).ifPresent(inv -> {
                inv.setReserved(Math.max(0, inv.getReserved() - r.getQuantity()));
                inventory.save(inv);
                cacheAvailability(inv);
            });
            r.setStatus("RELEASED");
            reservations.save(r);
        }
    }

    public Integer cachedAvailability(String sku) {
        String cached = redis.opsForValue().get("inv:avail:" + sku);
        if (cached != null) return Integer.valueOf(cached);
        return inventory.findBySku(sku).map(inv -> {
            cacheAvailability(inv);
            return inv.available();
        }).orElse(null);
    }

    private void cacheAvailability(Inventory inv) {
        redis.opsForValue().set("inv:avail:" + inv.getSku(),
                String.valueOf(inv.available()), 60, TimeUnit.SECONDS);
    }
}
