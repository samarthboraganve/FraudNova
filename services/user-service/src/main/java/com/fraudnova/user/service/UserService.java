package com.fraudnova.user.service;

import com.fraudnova.user.dto.PageResponse;
import com.fraudnova.user.dto.UserResponse;
import com.fraudnova.user.entity.Role;
import com.fraudnova.user.entity.User;
import com.fraudnova.user.exception.BadRequestException;
import com.fraudnova.user.exception.ResourceNotFoundException;
import com.fraudnova.user.repository.RoleRepository;
import com.fraudnova.user.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final AuditService auditService;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository, RoleRepository roleRepository, AuditService auditService,
                       PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.auditService = auditService;
        this.passwordEncoder = passwordEncoder;
    }

    /** A wrong current password is a 400 (not 401), so the browser does not mistake it for an expired session. */
    @Transactional
    public void changePassword(Long userId, String currentPassword, String newPassword, String ip) {
        User user = find(userId);
        if (!passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            auditService.record(userId, "PASSWORD_CHANGE_FAILED", null, ip);
            throw new BadRequestException("Current password is incorrect");
        }
        if (passwordEncoder.matches(newPassword, user.getPasswordHash())) {
            throw new BadRequestException("The new password must be different from the current one");
        }
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        userRepository.save(user);
        auditService.record(userId, "PASSWORD_CHANGED", null, ip);
    }

    @Transactional(readOnly = true)
    public UserResponse getById(Long id) {
        return UserResponse.from(find(id));
    }

    @Transactional
    public UserResponse updateProfile(Long id, String fullName) {
        User user = find(id);
        user.setFullName(fullName.trim());
        return UserResponse.from(userRepository.save(user));
    }

    @Transactional(readOnly = true)
    public PageResponse<UserResponse> list(String query, Pageable pageable) {
        Page<User> page = (query == null || query.isBlank())
                ? userRepository.findAll(pageable)
                : userRepository.search(query.trim(), pageable);
        return PageResponse.from(page, UserResponse::from);
    }

    @Transactional
    public UserResponse updateRoles(Long targetId, Set<String> roleNames, Long actorId, String ip) {
        User user = find(targetId);
        List<Role> roles = roleRepository.findByNameIn(roleNames);
        if (roles.size() != roleNames.size()) {
            throw new BadRequestException("One or more roles do not exist");
        }
        if (targetId.equals(actorId) && !roleNames.contains("ADMIN")) {
            throw new BadRequestException("You cannot remove your own ADMIN role");
        }
        user.setRoles(new HashSet<>(roles));
        User saved = userRepository.save(user);
        auditService.record(actorId, "ROLES_CHANGED", "target=" + targetId + " roles=" + roleNames, ip);
        return UserResponse.from(saved);
    }

    @Transactional
    public UserResponse updateStatus(Long targetId, boolean enabled, Long actorId, String ip) {
        if (targetId.equals(actorId) && !enabled) {
            throw new BadRequestException("You cannot disable your own account");
        }
        User user = find(targetId);
        user.setEnabled(enabled);
        User saved = userRepository.save(user);
        auditService.record(actorId, enabled ? "USER_ENABLED" : "USER_DISABLED", "target=" + targetId, ip);
        return UserResponse.from(saved);
    }

    private User find(Long id) {
        return userRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("User " + id + " not found"));
    }
}
