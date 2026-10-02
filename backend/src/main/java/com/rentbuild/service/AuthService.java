package com.rentbuild.service;

import java.util.Locale;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.rentbuild.dto.AuthResponse;
import com.rentbuild.dto.LoginRequest;
import com.rentbuild.dto.RegisterRequest;
import com.rentbuild.dto.UserResponse;
import com.rentbuild.entity.Role;
import com.rentbuild.entity.User;
import com.rentbuild.exception.ConflictException;
import com.rentbuild.exception.NotFoundException;
import com.rentbuild.exception.TooManyRequestsException;
import com.rentbuild.exception.UnauthorizedException;
import com.rentbuild.repository.UserRepository;
import com.rentbuild.security.CurrentUser;
import com.rentbuild.security.JwtService;
import com.rentbuild.security.LoginAttemptService;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final LoginAttemptService loginAttemptService;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, JwtService jwtService,
                       LoginAttemptService loginAttemptService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.loginAttemptService = loginAttemptService;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String email = normalize(request.email());
        if (userRepository.existsByEmail(email)) {
            throw new ConflictException("An account with this email already exists");
        }
        User user = new User(request.name().trim(), email, request.phone().trim(),
                passwordEncoder.encode(request.password()), Role.valueOf(request.role()));
        userRepository.save(user);
        return new AuthResponse(jwtService.generateToken(user), UserResponse.from(user));
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request, String ip) {
        String email = normalize(request.email());
        if (loginAttemptService.isBlocked(email, ip)) {
            throw new TooManyRequestsException("Too many failed login attempts. Try again in 15 minutes");
        }
        User user = userRepository.findByEmail(email).orElse(null);
        if (user == null || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            loginAttemptService.recordFailure(email, ip);
            throw new UnauthorizedException("Email or password is incorrect");
        }
        if (!user.isActive()) {
            throw new UnauthorizedException("Your account has been deactivated. Contact support");
        }
        loginAttemptService.reset(email, ip);
        return new AuthResponse(jwtService.generateToken(user), UserResponse.from(user));
    }

    @Transactional(readOnly = true)
    public UserResponse me(CurrentUser currentUser) {
        return userRepository.findById(currentUser.id())
                .map(UserResponse::from)
                .orElseThrow(() -> new NotFoundException("User not found"));
    }

    private String normalize(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
