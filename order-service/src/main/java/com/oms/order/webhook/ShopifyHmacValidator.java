package com.oms.order.webhook;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;

/**
 * Verifies Shopify's HMAC-SHA256 signature over the RAW request body. The raw bytes must be
 * used verbatim -- re-serializing parsed JSON will change byte order/whitespace and break the
 * signature. Comparison is constant-time to avoid timing side channels.
 */
@Component
public class ShopifyHmacValidator {

    private final byte[] secret;

    public ShopifyHmacValidator(@Value("${shopify.webhook.secret}") String secret) {
        this.secret = secret.getBytes(StandardCharsets.UTF_8);
    }

    public boolean isValid(byte[] rawBody, String hmacHeader) {
        if (hmacHeader == null || hmacHeader.isBlank()) return false;
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            byte[] digest = mac.doFinal(rawBody);
            String computed = Base64.getEncoder().encodeToString(digest);
            return MessageDigest.isEqual(
                    computed.getBytes(StandardCharsets.UTF_8),
                    hmacHeader.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            return false;
        }
    }
}
