package com.fraudnova.gateway.filter;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtVerifierTest {

    private static final String SECRET = "unit-test-secret-that-is-at-least-32-chars-long";
    private final JwtVerifier verifier = new JwtVerifier(SECRET);

    private String token(String secret, String issuer, long expiresInMs) {
        SecretKey key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        return Jwts.builder().issuer(issuer).subject("1")
                .expiration(new Date(System.currentTimeMillis() + expiresInMs)).signWith(key).compact();
    }

    @Test
    void acceptsAValidToken() {
        assertTrue(verifier.isValid(token(SECRET, "fraudnova", 60_000)));
    }

    @Test
    void rejectsWrongSecretWrongIssuerExpiredAndGarbage() {
        assertFalse(verifier.isValid(token("another-secret-that-is-also-32-characters-long", "fraudnova", 60_000)));
        assertFalse(verifier.isValid(token(SECRET, "someone-else", 60_000)));
        assertFalse(verifier.isValid(token(SECRET, "fraudnova", -60_000)));
        assertFalse(verifier.isValid("not.a.jwt"));
        assertFalse(verifier.isValid(""));
    }
}
