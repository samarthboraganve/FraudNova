package com.fraudnova.user.security;

import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtServiceTest {

    private static final String SECRET = "unit-test-secret-that-is-at-least-32-chars-long";

    @Test
    void tokenRoundTripKeepsAllClaims() {
        JwtService service = new JwtService(SECRET, 60);
        String token = service.generateToken(42L, "ada@example.com", "ACC-1234ABCD", List.of("USER", "FRAUD_ANALYST"));

        AuthenticatedUser user = service.parse(token);

        assertEquals(42L, user.userId());
        assertEquals("ada@example.com", user.email());
        assertEquals("ACC-1234ABCD", user.accountRef());
        assertTrue(user.hasRole("FRAUD_ANALYST"));
        assertTrue(user.isStaff());
    }

    @Test
    void plainUserIsNotStaff() {
        JwtService service = new JwtService(SECRET, 60);
        AuthenticatedUser user = service.parse(service.generateToken(1L, "u@example.com", "ACC-1", List.of("USER")));
        assertTrue(!user.isStaff());
    }

    @Test
    void rejectsTokenSignedWithAnotherSecret() {
        String token = new JwtService("a-completely-different-secret-with-32-plus-chars", 60)
                .generateToken(1L, "u@example.com", "ACC-1", List.of("USER"));
        assertThrows(JwtException.class, () -> new JwtService(SECRET, 60).parse(token));
    }

    @Test
    void rejectsExpiredToken() {
        JwtService service = new JwtService(SECRET, -1);
        String token = service.generateToken(1L, "u@example.com", "ACC-1", List.of("USER"));
        assertThrows(JwtException.class, () -> service.parse(token));
    }

    @Test
    void rejectsTamperedToken() {
        JwtService service = new JwtService(SECRET, 60);
        String token = service.generateToken(1L, "u@example.com", "ACC-1", List.of("USER"));
        String tampered = token.substring(0, token.length() - 2) + (token.endsWith("AA") ? "BB" : "AA");
        assertThrows(JwtException.class, () -> service.parse(tampered));
    }

    @Test
    void rejectsGarbage() {
        assertThrows(JwtException.class, () -> new JwtService(SECRET, 60).parse("not.a.jwt"));
    }

    @Test
    void rejectsTooShortSecret() {
        assertThrows(RuntimeException.class, () -> new JwtService("short", 60));
    }
}
