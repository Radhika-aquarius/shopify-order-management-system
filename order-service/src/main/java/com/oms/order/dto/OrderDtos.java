package com.oms.order.dto;

import com.oms.order.entity.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public class OrderDtos {

    public record OrderItemView(String sku, String title, int quantity, BigDecimal unitPrice) {}

    public record OrderView(
            Long id,
            String shopifyOrderId,
            String orderNumber,
            String customerEmail,
            BigDecimal totalAmount,
            String currency,
            OrderStatus orderStatus,
            PaymentStatus paymentStatus,
            FulfillmentStatus fulfillmentStatus,
            String shiprocketShipmentId,
            List<OrderItemView> items,
            Instant createdAt,
            Instant updatedAt
    ) {
        public static OrderView from(Order o) {
            List<OrderItemView> items = o.getItems().stream()
                    .map(i -> new OrderItemView(i.getSku(), i.getTitle(), i.getQuantity(), i.getUnitPrice()))
                    .toList();
            return new OrderView(o.getId(), o.getShopifyOrderId(), o.getOrderNumber(),
                    o.getCustomerEmail(), o.getTotalAmount(), o.getCurrency(),
                    o.getOrderStatus(), o.getPaymentStatus(), o.getFulfillmentStatus(),
                    o.getShiprocketShipmentId(), items, o.getCreatedAt(), o.getUpdatedAt());
        }
    }

    public record StatusPatchRequest(OrderStatus orderStatus, String reason) {}
}
