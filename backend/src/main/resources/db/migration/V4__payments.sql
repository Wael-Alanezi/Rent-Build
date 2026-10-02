CREATE TABLE payments (
    id                  BIGINT       NOT NULL AUTO_INCREMENT,
    booking_id          BIGINT       NOT NULL,
    provider            VARCHAR(10)  NOT NULL,
    provider_payment_id VARCHAR(100) NOT NULL,
    amount_halalas      BIGINT       NOT NULL,
    currency            CHAR(3)      NOT NULL,
    status              VARCHAR(10)  NOT NULL,
    failure_reason      VARCHAR(255) NULL,
    paid_booking_id     BIGINT GENERATED ALWAYS AS (IF(status = 'PAID', booking_id, NULL)) STORED,
    created_at          DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_payments_booking FOREIGN KEY (booking_id) REFERENCES bookings (id),
    CONSTRAINT uk_payments_provider_id UNIQUE (provider_payment_id),
    CONSTRAINT uk_payments_paid_booking UNIQUE (paid_booking_id),
    CONSTRAINT ck_payments_provider CHECK (provider IN ('MOYASAR', 'MOCK')),
    CONSTRAINT ck_payments_status CHECK (status IN ('PAID', 'FAILED')),
    CONSTRAINT ck_payments_amount CHECK (amount_halalas > 0)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;
