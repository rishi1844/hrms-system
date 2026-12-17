CREATE TABLE IF NOT EXISTS audit_logs (
    id BIGINT NOT NULL AUTO_INCREMENT,
    action VARCHAR(48) NOT NULL,
    entity_type VARCHAR(32) NOT NULL,
    entity_id BIGINT NOT NULL,
    actor_user_id BIGINT NOT NULL,
    occurred_at DATETIME(6) NOT NULL,
    description VARCHAR(120) NOT NULL,
    PRIMARY KEY (id),
    KEY ix_audit_time_id (occurred_at, id),
    KEY ix_audit_subject (entity_type, entity_id, occurred_at, id),
    KEY ix_audit_actor (actor_user_id, occurred_at, id),
    CONSTRAINT fk_audit_actor FOREIGN KEY (actor_user_id) REFERENCES users (id)
) ENGINE=InnoDB;
