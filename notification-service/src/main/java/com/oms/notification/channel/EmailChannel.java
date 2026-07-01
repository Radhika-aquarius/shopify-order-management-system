package com.oms.notification.channel;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class EmailChannel implements NotificationChannel {

    private static final Logger log = LoggerFactory.getLogger(EmailChannel.class);

    @Override public Type type() { return Type.EMAIL; }

    @Override
    public void send(String recipient, String message) {
        // Real impl would call an EMAIL provider SDK/API here.
        log.info("[EMAIL] -> {} : {}", recipient, message);
    }
}
