package com.rentbuild.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.rentbuild.dto.AuthResponse;
import com.rentbuild.dto.LoginRequest;
import com.rentbuild.dto.RegisterRequest;
import com.rentbuild.entity.Role;
import com.rentbuild.entity.User;
import com.rentbuild.exception.ConflictException;
import com.rentbuild.exception.TooManyRequestsException;
import com.rentbuild.exception.UnauthorizedException;
import com.rentbuild.repository.UserRepository;
import com.rentbuild.security.JwtService;
import com.rentbuild.security.LoginAttemptService;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    private static final String IP = "10.0.0.1";

    @Mock
    private UserRepository userRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private JwtService jwtService;
    @Mock
    private LoginAttemptService loginAttemptService;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(userRepository, passwordEncoder, jwtService, loginAttemptService);
    }

    @Test
    void registerNormalizesEmailHashesPasswordAndReturnsToken() {
        when(userRepository.existsByEmail("sara@example.sa")).thenReturn(false);
        when(passwordEncoder.encode("Secret123")).thenReturn("hashed");
        when(jwtService.generateToken(any(User.class))).thenReturn("token");

        AuthResponse response = authService.register(
                new RegisterRequest(" Sara ", " Sara@Example.SA ", "+966500000000", "Secret123", "RENTER"));

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(saved.capture());
        assertThat(saved.getValue().getEmail()).isEqualTo("sara@example.sa");
        assertThat(saved.getValue().getName()).isEqualTo("Sara");
        assertThat(saved.getValue().getPasswordHash()).isEqualTo("hashed");
        assertThat(saved.getValue().getRole()).isEqualTo(Role.RENTER);
        assertThat(response.token()).isEqualTo("token");
    }

    @Test
    void registerRejectsDuplicateEmail() {
        when(userRepository.existsByEmail("taken@example.sa")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(
                new RegisterRequest("Sara", "taken@example.sa", "+966500000000", "Secret123", "OWNER")))
                .isInstanceOf(ConflictException.class)
                .hasMessage("An account with this email already exists");
        verify(userRepository, never()).save(any());
    }

    @Test
    void loginSucceedsAndResetsFailedAttempts() {
        User user = new User("Sara", "sara@example.sa", "+966500000000", "hashed", Role.OWNER);
        when(userRepository.findByEmail("sara@example.sa")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("Secret123", "hashed")).thenReturn(true);
        when(jwtService.generateToken(user)).thenReturn("token");

        AuthResponse response = authService.login(new LoginRequest("SARA@example.sa", "Secret123"), IP);

        assertThat(response.token()).isEqualTo("token");
        assertThat(response.user().role()).isEqualTo(Role.OWNER);
        verify(loginAttemptService).reset("sara@example.sa", IP);
    }

    @Test
    void loginWithWrongPasswordRecordsFailure() {
        User user = new User("Sara", "sara@example.sa", "+966500000000", "hashed", Role.OWNER);
        when(userRepository.findByEmail("sara@example.sa")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong", "hashed")).thenReturn(false);

        assertThatThrownBy(() -> authService.login(new LoginRequest("sara@example.sa", "wrong"), IP))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessage("Email or password is incorrect");
        verify(loginAttemptService).recordFailure("sara@example.sa", IP);
    }

    @Test
    void loginWithUnknownEmailGivesSameMessage() {
        when(userRepository.findByEmail("ghost@example.sa")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.login(new LoginRequest("ghost@example.sa", "whatever1"), IP))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessage("Email or password is incorrect");
    }

    @Test
    void loginIsRejectedWhenBlocked() {
        when(loginAttemptService.isBlocked("sara@example.sa", IP)).thenReturn(true);

        assertThatThrownBy(() -> authService.login(new LoginRequest("sara@example.sa", "Secret123"), IP))
                .isInstanceOf(TooManyRequestsException.class);
        verify(userRepository, never()).findByEmail(any());
    }

    @Test
    void inactiveUserCannotLogin() {
        User user = new User("Sara", "sara@example.sa", "+966500000000", "hashed", Role.RENTER);
        user.setActive(false);
        when(userRepository.findByEmail("sara@example.sa")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("Secret123", "hashed")).thenReturn(true);

        assertThatThrownBy(() -> authService.login(new LoginRequest("sara@example.sa", "Secret123"), IP))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessage("Your account has been deactivated. Contact support");
    }
}
