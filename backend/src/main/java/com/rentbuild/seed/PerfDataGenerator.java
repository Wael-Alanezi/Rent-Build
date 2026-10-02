package com.rentbuild.seed;

import java.math.BigDecimal;
import java.net.URI;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Profile;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import com.rentbuild.entity.BookingStatus;
import com.rentbuild.entity.City;
import com.rentbuild.entity.VehicleType;

@Component
@Profile("perf")
public class PerfDataGenerator {

    private static final Logger log = LoggerFactory.getLogger(PerfDataGenerator.class);
    private static final int BATCH = 2000;
    private static final Set<String> LOCAL_HOSTS = Set.of("localhost", "127.0.0.1", "perf-mysql");
    private static final BookingStatus[] STATUSES = {
            BookingStatus.CONFIRMED, BookingStatus.CONFIRMED, BookingStatus.CONFIRMED, BookingStatus.APPROVED,
            BookingStatus.PENDING, BookingStatus.PENDING, BookingStatus.REJECTED, BookingStatus.CANCELLED,
            BookingStatus.EXPIRED, BookingStatus.CONFIRMED};

    private final JdbcTemplate jdbc;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;
    private final int vehicles;
    private final int owners;
    private final int renters;

    public PerfDataGenerator(JdbcTemplate jdbc, PasswordEncoder passwordEncoder, Clock clock,
                             @Value("${app.perf.vehicles}") int vehicles,
                             @Value("${app.perf.owners}") int owners,
                             @Value("${app.perf.renters}") int renters,
                             @Value("${spring.datasource.url}") String datasourceUrl) {
        if (!isLocalDatabase(datasourceUrl)) {
            throw new IllegalStateException("Perf data may only be generated on a local database");
        }
        this.jdbc = jdbc;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
        this.vehicles = vehicles;
        this.owners = owners;
        this.renters = renters;
    }

    static boolean isLocalDatabase(String url) {
        if (url == null || !url.startsWith("jdbc:")) {
            return false;
        }
        try {
            String host = URI.create(url.substring(5)).getHost();
            return host != null && LOCAL_HOSTS.contains(host);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    @EventListener(ApplicationReadyEvent.class)
    public void generate() {
        Long existing = jdbc.queryForObject("select count(*) from vehicles", Long.class);
        if (existing != null && existing >= vehicles) {
            log.info("Perf data already present ({} vehicles)", existing);
            return;
        }
        long started = System.currentTimeMillis();
        Random random = new Random(42);
        LocalDateTime now = LocalDateTime.now(clock);
        LocalDate today = LocalDate.now(clock);

        String hash = passwordEncoder.encode(DataSeeder.DEMO_PASSWORD);
        List<Object[]> users = new ArrayList<>();
        for (int i = 1; i <= owners; i++) {
            users.add(new Object[]{"Perf Owner " + i, "perf-owner" + i + "@rentbuild.sa", "+966510000000", hash, "OWNER",
                    Timestamp.valueOf(now)});
        }
        for (int i = 1; i <= renters; i++) {
            users.add(new Object[]{"Perf Renter " + i, "perf-renter" + i + "@rentbuild.sa", "+966520000000", hash,
                    "RENTER", Timestamp.valueOf(now)});
        }
        jdbc.batchUpdate("insert into users (name, email, phone, password_hash, role, active, demo_protected, created_at) "
                + "values (?, ?, ?, ?, ?, 1, 0, ?)", users);
        Long firstOwner = jdbc.queryForObject("select min(id) from users where email like 'perf-owner%'", Long.class);
        Long firstRenter = jdbc.queryForObject("select min(id) from users where email like 'perf-renter%'", Long.class);

        VehicleType[] types = VehicleType.values();
        City[] cities = City.values();
        List<Object[]> rows = new ArrayList<>();
        for (int i = 0; i < vehicles; i++) {
            VehicleType type = types[random.nextInt(types.length)];
            rows.add(new Object[]{firstOwner + random.nextInt(owners), type.name(), type.getLabel() + " P" + i,
                    "Generated vehicle for load testing the search endpoint.",
                    BigDecimal.valueOf(200 + random.nextInt(5800)), cities[random.nextInt(cities.length)].name(),
                    "Area " + random.nextInt(50), 2010 + random.nextInt(16), 1 + random.nextInt(3),
                    random.nextInt(100) < 95 ? "AVAILABLE" : "UNAVAILABLE", random.nextInt(100) < 98 ? 1 : 0,
                    Timestamp.valueOf(now.minusMinutes(random.nextInt(525600)))});
            if (rows.size() == BATCH) {
                insertVehicles(rows);
            }
        }
        insertVehicles(rows);
        Long firstVehicle = jdbc.queryForObject("select min(id) from vehicles where model like '% P%'", Long.class);

        List<Object[]> bookings = new ArrayList<>();
        for (int i = 0; i < vehicles; i++) {
            long vehicleId = firstVehicle + i;
            for (int k = 0; k < 2; k++) {
                LocalDate start = today.plusDays(k * 180L + random.nextInt(150));
                int days = 1 + random.nextInt(10);
                BigDecimal price = BigDecimal.valueOf(200 + random.nextInt(5800));
                BookingStatus status = STATUSES[random.nextInt(STATUSES.length)];
                bookings.add(new Object[]{vehicleId, firstRenter + random.nextInt(renters), Date.valueOf(start),
                        Date.valueOf(start.plusDays(days - 1L)), days, price, price.multiply(BigDecimal.valueOf(days)),
                        status.name(), status == BookingStatus.APPROVED ? Timestamp.valueOf(now.plusHours(20)) : null,
                        Timestamp.valueOf(now.minusDays(random.nextInt(30)))});
                if (bookings.size() == BATCH) {
                    insertBookings(bookings);
                }
            }
        }
        insertBookings(bookings);
        log.info("Generated {} vehicles and {} bookings in {} s", vehicles, vehicles * 2,
                (System.currentTimeMillis() - started) / 1000);
    }

    private void insertVehicles(List<Object[]> rows) {
        jdbc.batchUpdate("insert into vehicles (owner_id, type, model, description, price_per_day, city, area, "
                + "manufacture_year, min_rental_days, availability_status, active, created_at) "
                + "values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)", rows);
        rows.clear();
    }

    private void insertBookings(List<Object[]> rows) {
        jdbc.batchUpdate("insert into bookings (vehicle_id, renter_id, start_date, end_date, days, price_per_day, "
                + "total_cost, status, approved_until, created_at) values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)", rows);
        rows.clear();
    }
}
