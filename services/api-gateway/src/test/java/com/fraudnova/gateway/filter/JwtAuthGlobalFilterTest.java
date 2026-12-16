package com.fraudnova.gateway.filter;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtAuthGlobalFilterTest {

    @Test
    void onlyLoginRegisterAndHealthArePublic() {
        assertTrue(JwtAuthGlobalFilter.isPublic("/api/auth/login"));
        assertTrue(JwtAuthGlobalFilter.isPublic("/api/auth/register"));
        assertTrue(JwtAuthGlobalFilter.isPublic("/actuator/health"));
        assertFalse(JwtAuthGlobalFilter.isPublic("/api/users/me"));
        assertFalse(JwtAuthGlobalFilter.isPublic("/api/transactions"));
        assertFalse(JwtAuthGlobalFilter.isPublic("/api/auth/login/../users"));
        assertFalse(JwtAuthGlobalFilter.isPublic("/actuator/env"));
    }
}
