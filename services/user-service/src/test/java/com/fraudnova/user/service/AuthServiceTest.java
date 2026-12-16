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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock UserRepository userRepository;
    @Mock RoleRepository roleRepository;
    @Mock AuditService auditService;

    private final PasswordEncoder encoder = new BCryptPasswordEncoder(4); // low cost keeps the test fast
    private final JwtService jwtService = new JwtService("unit-test-secret-that-is-at-least-32-chars-long", 60);
    private AuthService service;

    @BeforeEach
    void setUp() {
        service = new AuthService(userRepository, roleRepository, encoder, jwtService, auditService);
    }

    private User storedUser(String email, String rawPassword, boolean enabled) {
        Role role = new Role();
        role.setName("USER");
        User u = new User();
        u.setId(7L);
        u.setEmail(email);
        u.setPasswordHash(encoder.encode(rawPassword));
        u.setFullName("Test User");
        u.setAccountRef("ACC-TEST0001");
        u.setEnabled(enabled);
        u.setRoles(Set.of(role));
        return u;
    }

    // ---------- register ----------
    @Test
    void registerCreatesUserWithHashedPasswordAndUserRole() {
        Role userRole = new Role();
        userRole.setName("USER");
        when(userRepository.existsByEmailIgnoreCase("ada@example.com")).thenReturn(false);
        when(roleRepository.findByName("USER")).thenReturn(Optional.of(userRole));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(1L);
            return u;
        });

        UserResponse response = service.register(new RegisterRequest("  Ada@Example.com ", "Secret123", "Ada Lovelace"), "1.2.3.4");

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        User saved = captor.getValue();
        assertEquals("ada@example.com", saved.getEmail());
        assertNotEquals("Secret123", saved.getPasswordHash());
        assertTrue(encoder.matches("Secret123", saved.getPasswordHash()));
        assertTrue(saved.getAccountRef().startsWith("ACC-"));
        assertEquals(java.util.List.of("USER"), response.roles());
        verify(auditService).record(eq(1L), eq("USER_REGISTERED"), isNull(), eq("1.2.3.4"));
    }

    @Test
    void registerRejectsDuplicateEmail() {
        when(userRepository.existsByEmailIgnoreCase("ada@example.com")).thenReturn(true);
        assertThrows(DuplicateResourceException.class,
                () -> service.register(new RegisterRequest("ada@example.com", "Secret123", "Ada"), "ip"));
        verify(userRepository, never()).save(any());
    }

    // ---------- login ----------
    @Test
    void loginReturnsTokenForValidCredentials() {
        when(userRepository.findByEmailIgnoreCase("ada@example.com")).thenReturn(Optional.of(storedUser("ada@example.com", "Secret123", true)));

        AuthResponse response = service.login(new LoginRequest("ADA@example.com", "Secret123"), "ip");

        assertEquals("Bearer", response.tokenType());
        assertEquals(7L, jwtService.parse(response.accessToken()).userId());
        verify(auditService).record(eq(7L), eq("LOGIN_SUCCESS"), isNull(), eq("ip"));
    }

    @Test
    void loginRejectsWrongPasswordAndAuditsIt() {
        when(userRepository.findByEmailIgnoreCase("ada@example.com")).thenReturn(Optional.of(storedUser("ada@example.com", "Secret123", true)));

        assertThrows(InvalidCredentialsException.class, () -> service.login(new LoginRequest("ada@example.com", "Wrong123"), "ip"));
        verify(auditService).record(eq(7L), eq("LOGIN_FAILED"), anyString(), eq("ip"));
    }

    @Test
    void loginGivesTheSameErrorForUnknownEmail() {
        when(userRepository.findByEmailIgnoreCase("ghost@example.com")).thenReturn(Optional.empty());

        InvalidCredentialsException ex = assertThrows(InvalidCredentialsException.class,
                () -> service.login(new LoginRequest("ghost@example.com", "Secret123"), "ip"));
        assertEquals(AuthService.BAD_CREDENTIALS, ex.getMessage());
    }

    @Test
    void loginRejectsDisabledAccountEvenWithCorrectPassword() {
        when(userRepository.findByEmailIgnoreCase("ada@example.com")).thenReturn(Optional.of(storedUser("ada@example.com", "Secret123", false)));
        assertThrows(InvalidCredentialsException.class, () -> service.login(new LoginRequest("ada@example.com", "Secret123"), "ip"));
    }
}
