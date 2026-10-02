CREATE TABLE conversations (
    id              BIGINT      NOT NULL AUTO_INCREMENT,
    vehicle_id      BIGINT      NOT NULL,
    renter_id       BIGINT      NOT NULL,
    owner_id        BIGINT      NOT NULL,
    last_message_at DATETIME(6) NULL,
    created_at      DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_conversations_vehicle FOREIGN KEY (vehicle_id) REFERENCES vehicles (id),
    CONSTRAINT fk_conversations_renter FOREIGN KEY (renter_id) REFERENCES users (id),
    CONSTRAINT fk_conversations_owner FOREIGN KEY (owner_id) REFERENCES users (id),
    CONSTRAINT uk_conversations_vehicle_renter UNIQUE (vehicle_id, renter_id),
    INDEX idx_conversations_owner (owner_id, last_message_at),
    INDEX idx_conversations_renter (renter_id, last_message_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE messages (
    id              BIGINT        NOT NULL AUTO_INCREMENT,
    conversation_id BIGINT        NOT NULL,
    sender_id       BIGINT        NOT NULL,
    content         VARCHAR(2000) NOT NULL,
    sent_at         DATETIME(6)   NOT NULL,
    read_at         DATETIME(6)   NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_messages_conversation FOREIGN KEY (conversation_id) REFERENCES conversations (id) ON DELETE CASCADE,
    CONSTRAINT fk_messages_sender FOREIGN KEY (sender_id) REFERENCES users (id),
    CONSTRAINT ck_messages_content CHECK (CHAR_LENGTH(content) > 0),
    INDEX idx_messages_conversation (conversation_id, sent_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;
