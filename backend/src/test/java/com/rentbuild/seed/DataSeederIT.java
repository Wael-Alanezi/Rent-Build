package com.rentbuild.seed;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.TestPropertySource;

import com.rentbuild.entity.BookingStatus;
import com.rentbuild.entity.Role;
import com.rentbuild.repository.BookingRepository;
import com.rentbuild.repository.ConversationRepository;
import com.rentbuild.repository.PaymentRepository;
import com.rentbuild.repository.VehiclePhotoRepository;
import com.rentbuild.service.DemoResetJob;
import com.rentbuild.support.IntegrationTest;

@TestPropertySource(properties = "app.demo-mode=true")
class DataSeederIT extends IntegrationTest {

    @Autowired
    private DemoResetJob demoResetJob;

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired
    private ConversationRepository conversationRepository;

    @Autowired
    private VehiclePhotoRepository photoRepository;

    @Test
    void nightlyResetRestoresTheSeededDemoData() {
        createUser(Role.RENTER);

        demoResetJob.resetDemoData();

        assertThat(userRepository.count()).isEqualTo(7);
        assertThat(userRepository.findAll()).allMatch(u -> u.isDemoProtected() && u.isActive());
        assertThat(userRepository.findAll()).filteredOn(u -> u.getRole() == Role.OWNER).hasSize(3);
        assertThat(vehicleRepository.count()).isEqualTo(20);
        assertThat(photoRepository.count()).isEqualTo(20);
        assertThat(bookingRepository.findAll()).extracting(b -> b.getStatus())
                .contains(BookingStatus.PENDING, BookingStatus.APPROVED, BookingStatus.CONFIRMED,
                        BookingStatus.REJECTED, BookingStatus.CANCELLED);
        assertThat(paymentRepository.count()).isEqualTo(1);
        assertThat(conversationRepository.count()).isEqualTo(2);

        demoResetJob.resetDemoData();

        assertThat(userRepository.count()).isEqualTo(7);
        assertThat(vehicleRepository.count()).isEqualTo(20);
    }
}
