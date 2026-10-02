package com.rentbuild.dto;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;

import com.rentbuild.config.ClockConfig;

public final class Times {

    private Times() {
    }

    public static OffsetDateTime riyadh(LocalDateTime value) {
        return value == null ? null : value.atZone(ClockConfig.ZONE).toOffsetDateTime();
    }
}
