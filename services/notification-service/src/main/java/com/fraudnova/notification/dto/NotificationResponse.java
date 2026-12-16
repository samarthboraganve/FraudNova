package com.fraudnova.notification.dto;

import com.fraudnova.notification.entity.Notification;
import com.fraudnova.notification.entity.NotificationChannel;
import com.fraudnova.notification.entity.NotificationType;

import java.time.Instant;

public record NotificationResponse(Long id, NotificationType type, String title, String message,
                                   NotificationChannel channel, Instant createdAt, boolean read) {

    public static NotificationResponse from(Notification n, boolean read) {
        return new NotificationResponse(n.getId(), n.getType(), n.getTitle(), n.getMessage(), n.getChannel(),
                n.getCreatedAt(), read);
    }
}
