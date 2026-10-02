CREATE TABLE vehicles (
    id                  BIGINT        NOT NULL AUTO_INCREMENT,
    owner_id            BIGINT        NOT NULL,
    type                VARCHAR(20)   NOT NULL,
    model               VARCHAR(100)  NOT NULL,
    description         VARCHAR(2000) NOT NULL,
    price_per_day       DECIMAL(10,2) NOT NULL,
    city                VARCHAR(20)   NOT NULL,
    area                VARCHAR(100)  NOT NULL,
    manufacture_year    INT           NOT NULL,
    capacity            VARCHAR(60)   NULL,
    min_rental_days     INT           NOT NULL DEFAULT 1,
    availability_status VARCHAR(15)   NOT NULL,
    active              BIT(1)        NOT NULL DEFAULT 1,
    deleted_at          DATETIME(6)   NULL,
    created_at          DATETIME(6)   NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_vehicles_owner FOREIGN KEY (owner_id) REFERENCES users (id),
    CONSTRAINT ck_vehicles_price CHECK (price_per_day > 0),
    CONSTRAINT ck_vehicles_min_days CHECK (min_rental_days BETWEEN 1 AND 365),
    CONSTRAINT ck_vehicles_year CHECK (manufacture_year BETWEEN 1980 AND 2100),
    CONSTRAINT ck_vehicles_type CHECK (type IN ('EXCAVATOR', 'BULLDOZER', 'WHEEL_LOADER', 'BACKHOE_LOADER',
        'MOBILE_CRANE', 'DUMP_TRUCK', 'CONCRETE_MIXER', 'FORKLIFT', 'ROAD_ROLLER', 'MOTOR_GRADER')),
    CONSTRAINT ck_vehicles_city CHECK (city IN ('RIYADH', 'JEDDAH', 'DAMMAM', 'MAKKAH', 'MADINAH', 'KHOBAR')),
    CONSTRAINT ck_vehicles_availability CHECK (availability_status IN ('AVAILABLE', 'UNAVAILABLE'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE vehicle_photos (
    id           BIGINT      NOT NULL AUTO_INCREMENT,
    vehicle_id   BIGINT      NOT NULL,
    content_type VARCHAR(20) NOT NULL,
    data         MEDIUMBLOB  NOT NULL,
    sort_order   INT         NOT NULL,
    created_at   DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_photos_vehicle FOREIGN KEY (vehicle_id) REFERENCES vehicles (id) ON DELETE CASCADE,
    CONSTRAINT ck_photos_type CHECK (content_type IN ('image/jpeg', 'image/png', 'image/webp')),
    INDEX idx_photos_vehicle (vehicle_id, sort_order)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;
