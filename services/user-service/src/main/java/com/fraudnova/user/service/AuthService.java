package com.fraudnova.user.service;

import com.fraudnova.user.dto.AuthResponse;
import com.fraudnova.user.dto.LoginRequest;
import com.fraudnova.user.dto.RegisterRequest;
import com.fraudnova.user.dto.UserResponse;
import com.fraudnova.user.entity.Role;
import com.fraudnova.user.entity.User;
import com.fraudnova.user.exception.DuplicateResourceException;
import com.fraudnova.user.exception.InvalidCredentialsException;
import com.fraudnova.user.repository.RoleRepository;
import com.fraudnova.user.repository.UserRepository;
import com.fraudnova.user.security.JwtService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
public class AuthService {

    static final String BAD_CREDENTIALS = "Invalid email or password";

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuditService auditService;
    /** Used to spend the same time on unknown emails, so response time does not reveal which emails exist. */
    private final String dummyHash;

    public AuthService(UserRepository userRepository, RoleRepository roleRepository, PasswordEncoder passwordEncoder,
                       JwtService jwtService, AuditService auditService) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.auditService = auditService;
        this.dummyHash = passwordEncoder.encode("not-a-real-password");
    }

    /** Self-registration always creates a plain USER; elevated roles are granted by an admin only. */
    // Deliberately NOT @Transactional: the new user must be committed before the audit row references it.
    public UserResponse register(RegisterRequest request, String ip) {
        String email = normalise(request.email());
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new DuplicateResourceException("An account with this email already exists");
        }
        User user = newUser(email, request.password(), request.fullName(), "USER");
        User saved = userRepository.save(user);
        auditService.record(saved.getId(), "USER_REGISTERED", null, ip);
        return UserResponse.from(saved);
    }

    @Transactional
    public AuthResponse login(LoginRequest request, String ip) {
        String email = normalise(request.email());
        User user = userRepository.findByEmailIgnoreCase(email).orElse(null);

        boolean passwordMatches = passwordEncoder.matches(request.password(), user == null ? dummyHash : user.getPasswordHash());
        if (user == null || !passwordMatches || !user.isEnabled()) {
            auditService.record(user == null ? null : user.getId(), "LOGIN_FAILED", "email=" + email, ip);
            throw new InvalidCredentialsException(BAD_CREDENTIALS);
        }

        user.setLastLoginAt(Instant.now());
        userRepository.save(user);
        auditService.record(user.getId(), "LOGIN_SUCCESS", null, ip);

        String token = jwtService.generateToken(user.getId(), user.getEmail(), user.getAccountRef(),
                user.getRoles().stream().map(Role::getName).toList());
        return AuthResponse.bearer(token, jwtService.expiresInSeconds(), UserResponse.from(user));
    }

    /** Shared by self-registration and the startup bootstrap. */
    User newUser(String email, String rawPassword, String fullName, String roleName) {
        Role role = roleRepository.findByName(roleName)
                .orElseThrow(() -> new IllegalStateException("Role " + roleName + " is missing; run the Flyway migrations"));
        User user = new User();
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(rawPassword));
        user.setFullName(fullName.trim());
        user.setAccountRef("ACC-" + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase(Locale.ROOT));
        user.setRoles(Set.of(role));
        return user;
    }

    static String normalise(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
