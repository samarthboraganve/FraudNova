package com.fraudnova.user.controller;

import com.fraudnova.user.dto.ChangePasswordRequest;
import com.fraudnova.user.dto.PageResponse;
import com.fraudnova.user.dto.UpdateProfileRequest;
import com.fraudnova.user.dto.UpdateRolesRequest;
import com.fraudnova.user.dto.UpdateStatusRequest;
import com.fraudnova.user.dto.UserResponse;
import com.fraudnova.user.security.AuthenticatedUser;
import com.fraudnova.user.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/me")
    public UserResponse me(@AuthenticationPrincipal AuthenticatedUser me) {
        return userService.getById(me.userId());
    }

    @PutMapping("/me")
    public UserResponse updateMe(@AuthenticationPrincipal AuthenticatedUser me,
                                 @Valid @RequestBody UpdateProfileRequest request) {
        return userService.updateProfile(me.userId(), request.fullName());
    }

    @PutMapping("/me/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(@AuthenticationPrincipal AuthenticatedUser me,
                               @Valid @RequestBody ChangePasswordRequest request, HttpServletRequest http) {
        userService.changePassword(me.userId(), request.currentPassword(), request.newPassword(), ClientIp.from(http));
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public PageResponse<UserResponse> list(@RequestParam(required = false) String q,
                                           @RequestParam(defaultValue = "0") int page,
                                           @RequestParam(defaultValue = "20") int size) {
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100), Sort.by("createdAt").descending());
        return userService.list(q, pageable);
    }

    @PatchMapping("/{id}/roles")
    @PreAuthorize("hasRole('ADMIN')")
    public UserResponse updateRoles(@PathVariable Long id, @Valid @RequestBody UpdateRolesRequest request,
                                    @AuthenticationPrincipal AuthenticatedUser me, HttpServletRequest http) {
        return userService.updateRoles(id, request.roles(), me.userId(), ClientIp.from(http));
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public UserResponse updateStatus(@PathVariable Long id, @Valid @RequestBody UpdateStatusRequest request,
                                     @AuthenticationPrincipal AuthenticatedUser me, HttpServletRequest http) {
        return userService.updateStatus(id, request.enabled(), me.userId(), ClientIp.from(http));
    }
}
