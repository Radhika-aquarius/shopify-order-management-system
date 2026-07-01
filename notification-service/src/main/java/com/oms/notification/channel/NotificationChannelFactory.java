package com.oms.notification.channel;

import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Factory: resolves a channel strategy by type. Spring injects every NotificationChannel bean,
 * so adding a new channel is just adding a @Component -- no edits here (open/closed).
 */
@Component
public class NotificationChannelFactory {

    private final Map<NotificationChannel.Type, NotificationChannel> registry =
            new EnumMap<>(NotificationChannel.Type.class);

    public NotificationChannelFactory(List<NotificationChannel> channels) {
        channels.forEach(c -> registry.put(c.type(), c));
    }

    public NotificationChannel get(NotificationChannel.Type type) {
        NotificationChannel channel = registry.get(type);
        if (channel == null) throw new IllegalArgumentException("No channel for " + type);
        return channel;
    }
}
