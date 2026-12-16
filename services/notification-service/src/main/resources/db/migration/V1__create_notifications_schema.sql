-- notifications_db: notification history.
-- A notification targets either one user or a whole role (e.g. every FRAUD_ANALYST).
-- Per-user read state for role broadcasts lives in notification_reads, so one analyst
-- reading an alert does not mark it read for everyone else.

CREATE TABLE notifications (
    id                BIGINT       NOT NULL AUTO_INCREMENT,
    recipient_user_id BIGINT       NULL,                   -- user id owned by user-service
    recipient_role    VARCHAR(20)  NULL,
    type              VARCHAR(20)  NOT NULL,
    title             VARCHAR(160) NOT NULL,
    message           TEXT         NOT NULL,
    channel           VARCHAR(20)  NOT NULL,
    source_event_id   VARCHAR(64)  NOT NULL,               -- Kafka eventId, prevents duplicate notifications
    created_at        DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    CONSTRAINT uq_notifications_event UNIQUE (source_event_id),
    CONSTRAINT ck_notifications_recipient CHECK (recipient_user_id IS NOT NULL OR recipient_role IS NOT NULL),
    CONSTRAINT ck_notifications_type    CHECK (type IN ('FRAUD_ALERT', 'SYSTEM')),
    CONSTRAINT ck_notifications_channel CHECK (channel IN ('IN_APP', 'EMAIL_SIMULATED')),
    INDEX idx_notifications_user_time (recipient_user_id, created_at),
    INDEX idx_notifications_role_time (recipient_role, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE notification_reads (
    notification_id BIGINT      NOT NULL,
    user_id         BIGINT      NOT NULL,
    read_at         DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (notification_id, user_id),
    CONSTRAINT fk_reads_notification FOREIGN KEY (notification_id) REFERENCES notifications (id) ON DELETE CASCADE,
    INDEX idx_reads_user (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
