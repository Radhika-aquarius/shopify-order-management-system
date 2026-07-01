package com.oms.notification.channel;

/** Strategy interface -- one implementation per delivery channel. */
public interface NotificationChannel {
    Type type();
    void send(String recipient, String message);

    enum Type { EMAIL, SMS, WHATSAPP }
}
