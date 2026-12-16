package com.fraudnova.user.dto;

import com.fraudnova.user.entity.Role;
import com.fraudnova.user.entity.User;

import java.time.Instant;
import java.util.List;

public record UserResponse(Long id, String email, String fullName, String accountRef, List<String> roles,
                           boolean enabled, Instant lastLoginAt, Instant createdAt) {

    public static UserResponse from(User user) {
        List<String> roleNames = user.getRoles().stream().map(Role::getName).sorted().toList();
        return new UserResponse(user.getId(), user.getEmail(), user.getFullName(), user.getAccountRef(),
                roleNames, user.isEnabled(), user.getLastLoginAt(), user.getCreatedAt());
    }
}
