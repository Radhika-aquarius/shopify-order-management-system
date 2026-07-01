package com.oms.notification.channel;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class WhatsAppChannel implements NotificationChannel {

    private static final Logger log = LoggerFactory.getLogger(WhatsAppChannel.class);

    @Override public Type type() { return Type.WHATSAPP; }

    @Override
    public void send(String recipient, String message) {
        // Real impl would call an WHATSAPP provider SDK/API here.
        log.info("[WHATSAPP] -> {} : {}", recipient, message);
    }
}
