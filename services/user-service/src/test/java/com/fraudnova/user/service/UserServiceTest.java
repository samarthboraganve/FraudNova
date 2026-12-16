package com.fraudnova.user.service;

import com.fraudnova.user.dto.UserResponse;
import com.fraudnova.user.entity.Role;
import com.fraudnova.user.entity.User;
import com.fraudnova.user.exception.BadRequestException;
import com.fraudnova.user.exception.ResourceNotFoundException;
import com.fraudnova.user.repository.RoleRepository;
import com.fraudnova.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock UserRepository userRepository;
    @Mock RoleRepository roleRepository;
    @Mock AuditService auditService;
    @Mock PasswordEncoder passwordEncoder;
    @InjectMocks UserService service;

    private Role role(String name) {
        Role r = new Role();
        r.setName(name);
        return r;
    }

    private User user(long id) {
        User u = new User();
        u.setId(id);
        u.setEmail("u" + id + "@example.com");
        u.setFullName("User " + id);
        u.setAccountRef("ACC-" + id);
        u.setRoles(new HashSet<>(Set.of(role("USER"))));
        return u;
    }

    @Test
    void adminCannotRemoveOwnAdminRole() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(user(1)));
        when(roleRepository.findByNameIn(Set.of("USER"))).thenReturn(List.of(role("USER")));
        assertThrows(BadRequestException.class, () -> service.updateRoles(1L, Set.of("USER"), 1L, "ip"));
        verify(userRepository, never()).save(any());
    }

    @Test
    void adminCanChangeAnotherUsersRoles() {
        when(userRepository.findById(2L)).thenReturn(Optional.of(user(2)));
        when(roleRepository.findByNameIn(Set.of("FRAUD_ANALYST"))).thenReturn(List.of(role("FRAUD_ANALYST")));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        UserResponse response = service.updateRoles(2L, Set.of("FRAUD_ANALYST"), 1L, "ip");

        assertEquals(List.of("FRAUD_ANALYST"), response.roles());
        verify(auditService).record(1L, "ROLES_CHANGED", "target=2 roles=[FRAUD_ANALYST]", "ip");
    }

    @Test
    void unknownRoleIsRejected() {
        when(userRepository.findById(2L)).thenReturn(Optional.of(user(2)));
        when(roleRepository.findByNameIn(Set.of("SUPERUSER"))).thenReturn(List.of());
        assertThrows(BadRequestException.class, () -> service.updateRoles(2L, Set.of("SUPERUSER"), 1L, "ip"));
    }

    @Test
    void adminCannotDisableOwnAccount() {
        assertThrows(BadRequestException.class, () -> service.updateStatus(1L, false, 1L, "ip"));
    }

    @Test
    void disablingAnotherUserWorksAndIsAudited() {
        when(userRepository.findById(2L)).thenReturn(Optional.of(user(2)));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        UserResponse response = service.updateStatus(2L, false, 1L, "ip");

        assertFalse(response.enabled());
        verify(auditService).record(1L, "USER_DISABLED", "target=2", "ip");
    }

    @Test
    void passwordChangeStoresANewHashAndIsAudited() {
        User u = user(2);
        u.setPasswordHash("old-hash");
        when(userRepository.findById(2L)).thenReturn(Optional.of(u));
        when(passwordEncoder.matches("OldPass123", "old-hash")).thenReturn(true);
        when(passwordEncoder.matches("NewPass456", "old-hash")).thenReturn(false);
        when(passwordEncoder.encode("NewPass456")).thenReturn("new-hash");

        service.changePassword(2L, "OldPass123", "NewPass456", "ip");

        assertEquals("new-hash", u.getPasswordHash());
        verify(userRepository).save(u);
        verify(auditService).record(2L, "PASSWORD_CHANGED", null, "ip");
    }

    @Test
    void wrongCurrentPasswordIsRejectedWithoutChangingAnything() {
        User u = user(2);
        u.setPasswordHash("old-hash");
        when(userRepository.findById(2L)).thenReturn(Optional.of(u));
        when(passwordEncoder.matches("Wrong123", "old-hash")).thenReturn(false);

        assertThrows(BadRequestException.class, () -> service.changePassword(2L, "Wrong123", "NewPass456", "ip"));
        assertEquals("old-hash", u.getPasswordHash());
        verify(userRepository, never()).save(any());
        verify(auditService).record(2L, "PASSWORD_CHANGE_FAILED", null, "ip");
    }

    @Test
    void newPasswordMustDifferFromTheCurrentOne() {
        User u = user(2);
        u.setPasswordHash("old-hash");
        when(userRepository.findById(2L)).thenReturn(Optional.of(u));
        when(passwordEncoder.matches("SamePass123", "old-hash")).thenReturn(true);
        assertThrows(BadRequestException.class, () -> service.changePassword(2L, "SamePass123", "SamePass123", "ip"));
        verify(userRepository, never()).save(any());
    }

    @Test
    void missingUserGives404() {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.getById(99L));
    }
}
