package com.oms.order.webhook;

import com.oms.order.service.OrderService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * Shopify webhook ingress. Consumes the RAW body (byte[]) so HMAC can be verified before any
 * parsing. Returns 200 fast after durable persistence; heavy work is async via the saga/outbox.
 */
@RestController
@RequestMapping("/webhooks/shopify")
public class ShopifyWebhookController {

    private final ShopifyHmacValidator hmac;
    private final OrderService orderService;

    public ShopifyWebhookController(ShopifyHmacValidator hmac, OrderService orderService) {
        this.hmac = hmac;
        this.orderService = orderService;
    }

    @PostMapping(value = "/orders", consumes = "application/json")
    public ResponseEntity<Void> orders(
            @RequestBody byte[] rawBody,
            @RequestHeader(value = "X-Shopify-Hmac-Sha256", required = false) String hmacHeader,
            @RequestHeader(value = "X-Shopify-Webhook-Id", required = false) String webhookId,
            @RequestHeader(value = "X-Shopify-Topic", required = false) String topic) {

        if (!hmac.isValid(rawBody, hmacHeader)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        if (webhookId == null || webhookId.isBlank()) {
            return ResponseEntity.badRequest().build();
        }
        orderService.ingestShopifyOrder(rawBody, webhookId, topic == null ? "orders/create" : topic);
        return ResponseEntity.ok().build();
    }
}
