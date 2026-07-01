package com.oms.order.repository;

import com.oms.order.entity.Order;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface OrderRepository extends JpaRepository<Order, Long> {
    Optional<Order> findByShopifyOrderId(String shopifyOrderId);
}
