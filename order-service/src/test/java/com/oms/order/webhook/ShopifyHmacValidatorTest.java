package com.oms.order.webhook;

import org.junit.jupiter.api.Test;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;

class ShopifyHmacValidatorTest {

    private final String secret = "dev-shopify-shared-secret";
    private final ShopifyHmacValidator validator = new ShopifyHmacValidator(secret);

    private String sign(byte[] body) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return Base64.getEncoder().encodeToString(mac.doFinal(body));
    }

    @Test
    void acceptsValidSignature() throws Exception {
        byte[] body = "{\"id\":123}".getBytes(StandardCharsets.UTF_8);
        assertTrue(validator.isValid(body, sign(body)));
    }

    @Test
    void rejectsTamperedBody() throws Exception {
        byte[] body = "{\"id\":123}".getBytes(StandardCharsets.UTF_8);
        String sig = sign(body);
        byte[] tampered = "{\"id\":999}".getBytes(StandardCharsets.UTF_8);
        assertFalse(validator.isValid(tampered, sig));
    }

    @Test
    void rejectsNullHeader() {
        assertFalse(validator.isValid("{}".getBytes(StandardCharsets.UTF_8), null));
    }
}
