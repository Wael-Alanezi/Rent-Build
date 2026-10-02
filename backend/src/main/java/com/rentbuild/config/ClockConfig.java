package com.rentbuild.config;

import java.time.Clock;
import java.time.ZoneId;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ClockConfig {

    public static final ZoneId ZONE = ZoneId.of("Asia/Riyadh");

    @Bean
    public Clock clock() {
        return Clock.system(ZONE);
    }
}
