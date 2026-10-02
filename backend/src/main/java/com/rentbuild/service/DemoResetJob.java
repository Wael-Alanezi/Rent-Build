package com.rentbuild.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.rentbuild.seed.DataSeeder;

@Component
@ConditionalOnProperty(name = "app.demo-mode", havingValue = "true")
public class DemoResetJob {

    private static final Logger log = LoggerFactory.getLogger(DemoResetJob.class);

    private final DataSeeder dataSeeder;

    public DemoResetJob(DataSeeder dataSeeder) {
        this.dataSeeder = dataSeeder;
    }

    @Scheduled(cron = "0 0 3 * * *", zone = "Asia/Riyadh")
    public void resetDemoData() {
        dataSeeder.reset();
        log.info("Demo data reset to the seeded state");
    }
}
