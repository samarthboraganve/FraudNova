package com.fraudnova.notification.entity;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

/** "User X has read notification Y": per-user read state for role-wide notifications. */
@Getter
@NoArgsConstructor
@Entity
@Table(name = "notification_reads")
public class NotificationRead {

    @EmbeddedId
    private NotificationReadId id;

    @Column(name = "read_at", nullable = false)
    private Instant readAt;

    public NotificationRead(Long notificationId, Long userId) {
        this.id = new NotificationReadId(notificationId, userId);
    }

    @PrePersist
    void onCreate() {
        this.readAt = Instant.now();
    }
}
