CREATE TABLE bookings (
    id             BIGINT        NOT NULL AUTO_INCREMENT,
    vehicle_id     BIGINT        NOT NULL,
    renter_id      BIGINT        NOT NULL,
    start_date     DATE          NOT NULL,
    end_date       DATE          NOT NULL,
    days           INT           NOT NULL,
    price_per_day  DECIMAL(10,2) NOT NULL,
    total_cost     DECIMAL(12,2) NOT NULL,
    status         VARCHAR(12)   NOT NULL,
    decided_at     DATETIME(6)   NULL,
    approved_until DATETIME(6)   NULL,
    created_at     DATETIME(6)   NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_bookings_vehicle FOREIGN KEY (vehicle_id) REFERENCES vehicles (id),
    CONSTRAINT fk_bookings_renter FOREIGN KEY (renter_id) REFERENCES users (id),
    CONSTRAINT ck_bookings_dates CHECK (end_date >= start_date),
    CONSTRAINT ck_bookings_days CHECK (days >= 1),
    CONSTRAINT ck_bookings_total CHECK (total_cost > 0),
    CONSTRAINT ck_bookings_status CHECK (status IN ('PENDING', 'APPROVED', 'CONFIRMED', 'REJECTED', 'CANCELLED', 'EXPIRED')),
    INDEX idx_bookings_vehicle_status_dates (vehicle_id, status, start_date, end_date),
    INDEX idx_bookings_renter_created (renter_id, created_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE audit_logs (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    actor_id    BIGINT       NULL,
    action      VARCHAR(40)  NOT NULL,
    entity_type VARCHAR(20)  NOT NULL,
    entity_id   BIGINT       NOT NULL,
    details     VARCHAR(500) NULL,
    created_at  DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_audit_actor FOREIGN KEY (actor_id) REFERENCES users (id),
    INDEX idx_audit_created (created_at),
    INDEX idx_audit_entity (entity_type, entity_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;
