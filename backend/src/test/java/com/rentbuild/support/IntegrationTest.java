package com.rentbuild.support;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.mysql.MySQLContainer;

import com.rentbuild.config.ClockConfig;
import com.rentbuild.entity.City;
import com.rentbuild.entity.Role;
import com.rentbuild.entity.User;
import com.rentbuild.entity.Vehicle;
import com.rentbuild.entity.VehicleType;
import com.rentbuild.repository.UserRepository;
import com.rentbuild.repository.VehicleRepository;
import com.rentbuild.security.JwtService;

import tools.jackson.databind.json.JsonMapper;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public abstract class IntegrationTest {

    protected static final String PASSWORD = "Password123";

    @ServiceConnection
    static final MySQLContainer MYSQL = new MySQLContainer("mysql:8.4");

    static {
        MYSQL.start();
    }

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected JsonMapper jsonMapper;

    @Autowired
    protected UserRepository userRepository;

    @Autowired
    protected VehicleRepository vehicleRepository;

    @Autowired
    protected PasswordEncoder passwordEncoder;

    @Autowired
    protected JwtService jwtService;

    protected User createUser(Role role) {
        String email = role.name().toLowerCase() + "-" + UUID.randomUUID() + "@test.sa";
        return userRepository.save(new User("Test " + role.name(), email, "+966500000000",
                passwordEncoder.encode(PASSWORD), role));
    }

    protected Vehicle createVehicle(User owner, int pricePerDay, City city) {
        Vehicle vehicle = new Vehicle(owner);
        vehicle.setType(VehicleType.EXCAVATOR);
        vehicle.setModel("Test excavator " + pricePerDay);
        vehicle.setDescription("Vehicle created by an integration test");
        vehicle.setPricePerDay(BigDecimal.valueOf(pricePerDay));
        vehicle.setCity(city);
        vehicle.setArea("Test area");
        vehicle.setManufactureYear(2021);
        return vehicleRepository.save(vehicle);
    }

    protected Vehicle createVehicle(User owner) {
        return createVehicle(owner, 1000, City.RIYADH);
    }

    protected static LocalDate today() {
        return LocalDate.now(ClockConfig.ZONE);
    }

    protected String bearer(User user) {
        return "Bearer " + jwtService.generateToken(user);
    }

    protected String json(Object value) {
        return jsonMapper.writeValueAsString(value);
    }
}
