package com.fraudnova.notification.security;

import java.util.Set;

/** The authenticated caller, rebuilt from the JWT on every request (no database lookup). */
public record AuthenticatedUser(Long userId, String email, String accountRef, Set<String> roles) {

    public boolean hasRole(String role) {
        return roles.contains(role);
    }

    /** ADMIN and FRAUD_ANALYST may see other people's data. */
    public boolean isStaff() {
        return roles.contains("ADMIN") || roles.contains("FRAUD_ANALYST");
    }
}
