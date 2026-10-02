package com.rentbuild.seed;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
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
import com.rentbuild.entity.Role;
import com.rentbuild.entity.User;
import com.rentbuild.entity.Vehicle;
import com.rentbuild.entity.VehiclePhoto;
import com.rentbuild.entity.VehicleType;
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
    private final PasswordEncoder passwordEncoder;

    public DataSeeder(@Value("${app.seed.enabled}") boolean enabled, UserRepository userRepository,
                      VehicleRepository vehicleRepository, VehiclePhotoRepository photoRepository,
                      PasswordEncoder passwordEncoder) {
        this.enabled = enabled;
        this.userRepository = userRepository;
        this.vehicleRepository = vehicleRepository;
        this.photoRepository = photoRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onReady() {
        if (enabled && !userRepository.existsByEmail(ADMIN_EMAIL)) {
            seed();
            log.info("Demo data seeded");
        }
    }

    @Transactional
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
