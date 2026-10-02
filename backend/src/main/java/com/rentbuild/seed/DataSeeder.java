package com.rentbuild.seed;

import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.rentbuild.entity.Role;
import com.rentbuild.entity.User;
import com.rentbuild.repository.UserRepository;

@Component
public class DataSeeder {

    public static final String DEMO_PASSWORD = "Password123!";
    public static final String ADMIN_EMAIL = "admin@rentbuild.sa";

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private final boolean enabled;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public DataSeeder(@Value("${app.seed.enabled}") boolean enabled, UserRepository userRepository,
                      PasswordEncoder passwordEncoder) {
        this.enabled = enabled;
        this.userRepository = userRepository;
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
        List<User> users = new ArrayList<>();
        users.add(user("Platform Admin", ADMIN_EMAIL, "+966500000001", hash, Role.ADMIN));
        users.add(user("Saleh Al-Harbi", "owner1@rentbuild.sa", "+966501110001", hash, Role.OWNER));
        users.add(user("Noura Al-Qahtani", "owner2@rentbuild.sa", "+966501110002", hash, Role.OWNER));
        users.add(user("Majed Al-Otaibi", "owner3@rentbuild.sa", "+966501110003", hash, Role.OWNER));
        users.add(user("Abdullah Al-Shehri", "renter1@rentbuild.sa", "+966502220001", hash, Role.RENTER));
        users.add(user("Reem Al-Dosari", "renter2@rentbuild.sa", "+966502220002", hash, Role.RENTER));
        users.add(user("Turki Al-Mutairi", "renter3@rentbuild.sa", "+966502220003", hash, Role.RENTER));
        userRepository.saveAll(users);
    }

    private User user(String name, String email, String phone, String hash, Role role) {
        User user = new User(name, email, phone, hash, role);
        user.setDemoProtected(true);
        return user;
    }
}
