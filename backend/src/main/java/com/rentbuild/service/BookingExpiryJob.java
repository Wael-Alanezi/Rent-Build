package com.rentbuild.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class BookingExpiryJob {

    private static final Logger log = LoggerFactory.getLogger(BookingExpiryJob.class);

    private final BookingService bookingService;

    public BookingExpiryJob(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    @Scheduled(fixedDelayString = "PT10M", initialDelayString = "PT1M")
    public void run() {
        int expired = 0;
        for (Long id : bookingService.findExpiryCandidates()) {
            if (bookingService.expireIfOverdue(id)) {
                expired++;
            }
        }
        if (expired > 0) {
            log.info("Expired {} bookings", expired);
        }
    }
}
