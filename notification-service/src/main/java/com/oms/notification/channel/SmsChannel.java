package com.oms.notification.channel;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class SmsChannel implements NotificationChannel {

    private static final Logger log = LoggerFactory.getLogger(SmsChannel.class);

    @Override public Type type() { return Type.SMS; }

    @Override
    public void send(String recipient, String message) {
        // Real impl would call an SMS provider SDK/API here.
        log.info("[SMS] -> {} : {}", recipient, message);
    }
}
