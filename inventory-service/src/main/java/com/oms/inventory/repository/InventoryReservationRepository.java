package com.oms.inventory.repository;

import com.oms.inventory.entity.InventoryReservation;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface InventoryReservationRepository extends JpaRepository<InventoryReservation, Long> {
    List<InventoryReservation> findByOrderId(Long orderId);
    boolean existsByOrderIdAndSku(Long orderId, String sku);
}
