package com.rentbuild.seed;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.io.ClassPathResource;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.rentbuild.entity.AvailabilityStatus;
import com.rentbuild.entity.Booking;
import com.rentbuild.entity.Conversation;
import com.rentbuild.entity.Message;
import com.rentbuild.entity.Payment;
import com.rentbuild.entity.Role;
import com.rentbuild.entity.User;
import com.rentbuild.entity.Vehicle;
import com.rentbuild.entity.VehiclePhoto;
import com.rentbuild.entity.VehicleType;
import com.rentbuild.repository.AuditLogRepository;
import com.rentbuild.repository.BookingRepository;
import com.rentbuild.repository.ConversationRepository;
import com.rentbuild.repository.MessageRepository;
import com.rentbuild.repository.PaymentRepository;
import com.rentbuild.repository.UserRepository;
import com.rentbuild.repository.VehiclePhotoRepository;
import com.rentbuild.repository.VehicleRepository;

@Component
public class DataSeeder {

    public static final String DEMO_PASSWORD = "Password123!";
    public static final String ADMIN_EMAIL = "admin@rentbuild.sa";

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private final boolean enabled;
    private final UserRepository userRepository;
    private final VehicleRepository vehicleRepository;
    private final VehiclePhotoRepository photoRepository;
    private final BookingRepository bookingRepository;
    private final PaymentRepository paymentRepository;
    private final ConversationRepository conversationRepository;
    private final MessageRepository messageRepository;
    private final AuditLogRepository auditLogRepository;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    public DataSeeder(@Value("${app.seed.enabled}") boolean enabled, UserRepository userRepository,
                      VehicleRepository vehicleRepository, VehiclePhotoRepository photoRepository,
                      BookingRepository bookingRepository, PaymentRepository paymentRepository,
                      ConversationRepository conversationRepository, MessageRepository messageRepository,
                      AuditLogRepository auditLogRepository, PasswordEncoder passwordEncoder, Clock clock) {
        this.enabled = enabled;
        this.userRepository = userRepository;
        this.vehicleRepository = vehicleRepository;
        this.photoRepository = photoRepository;
        this.bookingRepository = bookingRepository;
        this.paymentRepository = paymentRepository;
        this.conversationRepository = conversationRepository;
        this.messageRepository = messageRepository;
        this.auditLogRepository = auditLogRepository;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
    }

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void onReady() {
        if (enabled && !userRepository.existsByEmail(ADMIN_EMAIL)) {
            seed();
            log.info("Demo data seeded");
        }
    }

    @Transactional
    public void reset() {
        messageRepository.deleteAllInBatch();
        conversationRepository.deleteAllInBatch();
        paymentRepository.deleteAllInBatch();
        bookingRepository.deleteAllInBatch();
        auditLogRepository.deleteAllInBatch();
        photoRepository.deleteAllInBatch();
        vehicleRepository.deleteAllInBatch();
        userRepository.deleteAllInBatch();
        seed();
    }

    public void seed() {
        String hash = passwordEncoder.encode(DEMO_PASSWORD);
        User admin = user("Platform Admin", ADMIN_EMAIL, "+966500000001", hash, Role.ADMIN);
        List<User> owners = List.of(
                user("Saleh Al-Harbi", "owner1@rentbuild.sa", "+966501110001", hash, Role.OWNER),
                user("Noura Al-Qahtani", "owner2@rentbuild.sa", "+966501110002", hash, Role.OWNER),
                user("Majed Al-Otaibi", "owner3@rentbuild.sa", "+966501110003", hash, Role.OWNER));
        List<User> renters = List.of(
                user("Abdullah Al-Shehri", "renter1@rentbuild.sa", "+966502220001", hash, Role.RENTER),
                user("Reem Al-Dosari", "renter2@rentbuild.sa", "+966502220002", hash, Role.RENTER),
                user("Turki Al-Mutairi", "renter3@rentbuild.sa", "+966502220003", hash, Role.RENTER));
        userRepository.save(admin);
        userRepository.saveAll(owners);
        userRepository.saveAll(renters);

        List<Vehicle> vehicles = new ArrayList<>();
        List<VehiclePhoto> photos = new ArrayList<>();
        for (SeedVehicles.Item item : SeedVehicles.ITEMS) {
            Vehicle vehicle = new Vehicle(owners.get(item.owner() - 1));
            vehicle.setType(item.type());
            vehicle.setModel(item.model());
            vehicle.setDescription(item.description());
            vehicle.setPricePerDay(item.pricePerDay());
            vehicle.setCity(item.city());
            vehicle.setArea(item.area());
            vehicle.setManufactureYear(item.year());
            vehicle.setCapacity(item.capacity());
            vehicle.setMinRentalDays(item.minDays());
            vehicle.setAvailabilityStatus(item.available() ? AvailabilityStatus.AVAILABLE : AvailabilityStatus.UNAVAILABLE);
            vehicles.add(vehicle);
            photos.add(new VehiclePhoto(vehicle, "image/jpeg", image(item.type()), 1));
        }
        vehicleRepository.saveAll(vehicles);
        photoRepository.saveAll(photos);
        seedBookings(vehicles, renters);
        seedConversations(vehicles, renters);
    }

    private void seedConversations(List<Vehicle> vehicles, List<User> renters) {
        LocalDateTime now = LocalDateTime.now(clock);
        Vehicle excavator = vehicles.get(0);
        Conversation first = new Conversation(excavator, renters.get(0), excavator.getOwner());
        first.setLastMessageAt(now.minusMinutes(30));
        Vehicle backhoe = vehicles.get(8);
        Conversation second = new Conversation(backhoe, renters.get(1), backhoe.getOwner());
        second.setLastMessageAt(now.minusHours(3));
        conversationRepository.saveAll(List.of(first, second));

        messageRepository.saveAll(List.of(
                new Message(first, renters.get(0), "Hi Saleh, does the CAT 320 come with a breaker attachment?",
                        now.minusHours(2)),
                new Message(first, excavator.getOwner(), "Yes, a hydraulic breaker is available for 200 SAR extra per day.",
                        now.minusHours(1)),
                new Message(first, renters.get(0), "Great, I just sent a booking request for next week.",
                        now.minusMinutes(30)),
                new Message(second, renters.get(1), "Is an operator included with the JCB 3CX in Jeddah?",
                        now.minusHours(3))));
    }

    private void seedBookings(List<Vehicle> vehicles, List<User> renters) {
        LocalDate today = LocalDate.now(clock);
        LocalDateTime now = LocalDateTime.now(clock);
        List<Booking> bookings = new ArrayList<>();

        bookings.add(booking(vehicles.get(0), renters.get(0), today.plusDays(5), today.plusDays(8)));
        bookings.add(booking(vehicles.get(0), renters.get(1), today.plusDays(7), today.plusDays(9)));

        Booking awaitingPayment = booking(vehicles.get(3), renters.get(0), today.plusDays(10), today.plusDays(12));
        awaitingPayment.approve(now.minusHours(2), now.plusHours(22));
        bookings.add(awaitingPayment);

        Booking confirmed = booking(vehicles.get(1), renters.get(2), today.plusDays(3), today.plusDays(6));
        confirmed.approve(now.minusDays(1), now.plusHours(23));
        confirmed.confirm();
        bookings.add(confirmed);

        Booking rejected = booking(vehicles.get(7), renters.get(1), today.plusDays(2), today.plusDays(4));
        rejected.reject(now.minusDays(2));
        bookings.add(rejected);

        Booking cancelled = booking(vehicles.get(8), renters.get(2), today.plusDays(14), today.plusDays(15));
        cancelled.cancel(now.minusDays(1));
        bookings.add(cancelled);

        bookings.add(booking(vehicles.get(14), renters.get(2), today.plusDays(6), today.plusDays(10)));
        bookingRepository.saveAll(bookings);

        Payment payment = new Payment(confirmed, "MOCK", "mock_seed_" + confirmed.getId(),
                confirmed.getTotalCost().movePointRight(2).longValueExact(), "SAR");
        payment.markPaid();
        paymentRepository.save(payment);
    }

    private Booking booking(Vehicle vehicle, User renter, LocalDate start, LocalDate end) {
        int days = (int) ChronoUnit.DAYS.between(start, end) + 1;
        BigDecimal total = vehicle.getPricePerDay().multiply(BigDecimal.valueOf(days));
        return new Booking(vehicle, renter, start, end, days, vehicle.getPricePerDay(), total);
    }

    private User user(String name, String email, String phone, String hash, Role role) {
        User user = new User(name, email, phone, hash, role);
        user.setDemoProtected(true);
        return user;
    }

    private byte[] image(VehicleType type) {
        ClassPathResource resource = new ClassPathResource("seed/" + type.name().toLowerCase(Locale.ROOT) + ".jpg");
        try (InputStream in = resource.getInputStream()) {
            return in.readAllBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
