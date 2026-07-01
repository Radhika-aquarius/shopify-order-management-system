package com.oms.notification.service;

import com.oms.notification.channel.NotificationChannel;
import com.oms.notification.channel.NotificationChannelFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.concurrent.CompletableFuture;

/**
 * Dispatches notifications asynchronously on a bounded thread pool with bounded retries.
 * Exhausted retries would, in production, be routed to a DLQ topic (notification-dlt).
 */
@Service
public class NotificationDispatcher {

    private static final Logger log = LoggerFactory.getLogger(NotificationDispatcher.class);
    private static final int MAX_ATTEMPTS = 3;

    private final NotificationChannelFactory factory;

    public NotificationDispatcher(NotificationChannelFactory factory) {
        this.factory = factory;
    }

    @Async("notificationExecutor")
    public CompletableFuture<Void> dispatch(NotificationChannel.Type type,
                                            String recipient, String message) {
        RuntimeException last = null;
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            try {
                factory.get(type).send(recipient, message);
                return CompletableFuture.completedFuture(null);
            } catch (RuntimeException e) {
                last = e;
                log.warn("Notification attempt {}/{} failed for {} via {}",
                        attempt, MAX_ATTEMPTS, recipient, type);
            }
        }
        log.error("Notification exhausted retries -> DLQ (notification-dlt) for {}", recipient, last);
        return CompletableFuture.failedFuture(last);
    }
}
