package com.fraudnova.user.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.List;

/**
 * JWT handling. Every service uses the same HS256 secret (JWT_SECRET) so a token issued by the
 * user-service can be verified anywhere. The secret must be at least 32 characters; shorter
 * secrets make Keys.hmacShaKeyFor throw at startup (fail fast instead of running insecurely).
 */
@Service
public class JwtService {

    static final String ISSUER = "fraudnova";

    private final SecretKey key;
    private final long expirationMinutes;


    public JwtService(@Value("${app.jwt.secret}") String secret,
                      @Value("${app.jwt.expiration-minutes:60}") long expirationMinutes) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expirationMinutes = expirationMinutes;
    }


    /** Verifies signature, issuer and expiry; throws io.jsonwebtoken.JwtException when anything is wrong. */
    public AuthenticatedUser parse(String token) {
        Claims claims = Jwts.parser()
                .verifyWith(key)
                .requireIssuer(ISSUER)
                .build()
                .parseSignedClaims(token)
                .getPayload();

        Set<String> roles = new HashSet<>();
        Object rolesClaim = claims.get("roles");
        if (rolesClaim instanceof Collection<?> collection) {
            collection.forEach(r -> roles.add(String.valueOf(r)));
        }
        return new AuthenticatedUser(
                Long.valueOf(claims.getSubject()),
                claims.get("email", String.class),
                claims.get("accountRef", String.class),
                Set.copyOf(roles));
    }

    public String generateToken(Long userId, String email, String accountRef, Collection<String> roles) {
        Instant now = Instant.now();
        return Jwts.builder()
                .issuer(ISSUER)
                .subject(String.valueOf(userId))
                .claim("email", email)
                .claim("accountRef", accountRef)
                .claim("roles", List.copyOf(roles))
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(expirationMinutes, ChronoUnit.MINUTES)))
                .signWith(key)
                .compact();
    }

    public long expiresInSeconds() {
        return expirationMinutes * 60;
    }
}
