package com.oms.order.controller;

import com.oms.order.dto.OrderDtos.*;
import com.oms.order.entity.Order;
import com.oms.order.repository.OrderRepository;
import com.oms.order.service.OrderService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/orders")
public class OrderController {

    private final OrderRepository orders;
    private final OrderService orderService;

    public OrderController(OrderRepository orders, OrderService orderService) {
        this.orders = orders;
        this.orderService = orderService;
    }

    @GetMapping("/{id}")
    public ResponseEntity<OrderView> get(@PathVariable Long id) {
        return orders.findById(id)
                .map(OrderView::from)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PatchMapping("/{id}/status")
    public OrderView patchStatus(@PathVariable Long id,
                                 @Valid @RequestBody StatusPatchRequest req) {
        Order updated = orderService.changeOrderStatus(id, req.orderStatus(), req.reason());
        return OrderView.from(updated);
    }
}
