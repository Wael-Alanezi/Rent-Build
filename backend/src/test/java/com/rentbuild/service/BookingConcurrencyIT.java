package com.rentbuild.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.rentbuild.dto.BookingRequest;
import com.rentbuild.entity.Booking;
import com.rentbuild.entity.BookingStatus;
import com.rentbuild.entity.Role;
import com.rentbuild.entity.User;
import com.rentbuild.entity.Vehicle;
import com.rentbuild.exception.ConflictException;
import com.rentbuild.repository.BookingRepository;
import com.rentbuild.security.CurrentUser;
import com.rentbuild.support.IntegrationTest;

class BookingConcurrencyIT extends IntegrationTest {

    private static final int THREADS = 10;

    @Autowired
    private BookingService bookingService;

    @Autowired
    private BookingRepository bookingRepository;

    @RepeatedTest(5)
    void simultaneousApprovalsOfOverlappingRequestsApproveExactlyOne() throws Exception {
        User owner = createUser(Role.OWNER);
        Vehicle vehicle = createVehicle(owner);
        LocalDate start = today().plusDays(20);
        List<Long> bookingIds = new ArrayList<>();
        for (int i = 0; i < THREADS; i++) {
            CurrentUser renter = CurrentUser.from(createUser(Role.RENTER));
            BookingRequest request = new BookingRequest(vehicle.getId(), start.plusDays(i % 3), start.plusDays(3 + i % 3));
            bookingIds.add(bookingService.create(request, renter).id());
        }

        List<String> outcomes = runAtTheSameTime(bookingIds, id -> () -> {
            try {
                bookingService.approve(id, CurrentUser.from(owner));
                return "APPROVED";
            } catch (ConflictException e) {
                return "CONFLICT";
            }
        });

        assertThat(outcomes).filteredOn("APPROVED"::equals).hasSize(1);
        assertThat(outcomes).filteredOn("CONFLICT"::equals).hasSize(THREADS - 1);
        List<Booking> stored = bookingRepository.findAllById(bookingIds);
        assertThat(stored).filteredOn(b -> b.getStatus() == BookingStatus.APPROVED).hasSize(1);
        assertThat(stored).filteredOn(b -> b.getStatus() == BookingStatus.REJECTED).hasSize(THREADS - 1);
    }

    @RepeatedTest(5)
    void simultaneousRequestsAgainstAnApprovedBookingAreAllRejected() throws Exception {
        User owner = createUser(Role.OWNER);
        Vehicle vehicle = createVehicle(owner);
        LocalDate start = today().plusDays(50);
        Long approved = bookingService.create(new BookingRequest(vehicle.getId(), start, start.plusDays(4)),
                CurrentUser.from(createUser(Role.RENTER))).id();
        List<CurrentUser> renters = new ArrayList<>();
        for (int i = 0; i < THREADS; i++) {
            renters.add(CurrentUser.from(createUser(Role.RENTER)));
        }

        List<Long> indexes = new ArrayList<>();
        for (long i = 0; i <= THREADS; i++) {
            indexes.add(i);
        }
        List<String> outcomes = runAtTheSameTime(indexes, i -> () -> {
            try {
                if (i == THREADS) {
                    bookingService.approve(approved, CurrentUser.from(owner));
                    return "APPROVE_OK";
                }
                bookingService.create(new BookingRequest(vehicle.getId(), start.plusDays(2), start.plusDays(6)),
                        renters.get(i.intValue()));
                return "CREATED";
            } catch (ConflictException e) {
                return "CONFLICT";
            }
        });

        assertThat(outcomes).contains("APPROVE_OK");
        List<Booking> blocking = bookingRepository.findByVehicleIdAndStatusInAndEndDateGreaterThanEqualOrderByStartDate(
                vehicle.getId(), BookingStatus.BLOCKING, today());
        assertThat(blocking).hasSize(1);
        assertThat(blocking.get(0).getId()).isEqualTo(approved);
    }

    @Test
    void approvalsOfNonOverlappingRequestsDoNotBlockEachOther() throws Exception {
        User owner = createUser(Role.OWNER);
        Vehicle vehicle = createVehicle(owner);
        LocalDate start = today().plusDays(80);
        List<Long> bookingIds = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            BookingRequest request = new BookingRequest(vehicle.getId(), start.plusDays(i * 3L), start.plusDays(i * 3L + 1));
            bookingIds.add(bookingService.create(request, CurrentUser.from(createUser(Role.RENTER))).id());
        }

        List<String> outcomes = runAtTheSameTime(bookingIds, id -> () -> {
            bookingService.approve(id, CurrentUser.from(owner));
            return "APPROVED";
        });

        assertThat(outcomes).containsOnly("APPROVED").hasSize(5);
    }

    private <T> List<String> runAtTheSameTime(List<T> inputs, Function<T, Callable<String>> task)
            throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(inputs.size());
        CountDownLatch ready = new CountDownLatch(inputs.size());
        CountDownLatch go = new CountDownLatch(1);
        try {
            List<Future<String>> futures = new ArrayList<>();
            for (T input : inputs) {
                Callable<String> work = task.apply(input);
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    go.await();
                    return work.call();
                }));
            }
            ready.await(10, TimeUnit.SECONDS);
            go.countDown();
            List<String> outcomes = new ArrayList<>();
            for (Future<String> future : futures) {
                outcomes.add(future.get(60, TimeUnit.SECONDS));
            }
            return outcomes;
        } finally {
            pool.shutdownNow();
        }
    }
}
