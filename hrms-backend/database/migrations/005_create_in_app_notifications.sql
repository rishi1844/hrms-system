CREATE TABLE IF NOT EXISTS in_app_notifications (
    id BIGINT NOT NULL AUTO_INCREMENT,
    recipient_id BIGINT NOT NULL,
    type VARCHAR(48) NOT NULL,
    reference_id BIGINT NOT NULL,
    event_key VARCHAR(100) NOT NULL,
    message VARCHAR(500) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    read_at DATETIME(6) NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_notification_recipient_event (recipient_id, event_key),
    KEY ix_notification_recipient_created (recipient_id, created_at, id),
    KEY ix_notification_recipient_read (recipient_id, read_at),
    CONSTRAINT fk_notification_recipient FOREIGN KEY (recipient_id) REFERENCES users (id)
) ENGINE=InnoDB;
