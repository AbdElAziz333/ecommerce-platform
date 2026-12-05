package com.aziz.gateway.controller;

import com.aziz.gateway.dto.request.UpdatePasswordRequest;
import com.aziz.gateway.dto.response.UserDto;
import com.aziz.gateway.dto.request.UpdateUserRequest;
import com.aziz.gateway.service.AuthCookieService;
import com.aziz.gateway.service.AuthService;
import com.aziz.gateway.service.UserService;
import com.aziz.gateway.util.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/users/current")
@RequiredArgsConstructor
public class UserController {
    private final UserService service;
    private final AuthService authService;
    private final AuthCookieService cookies;

    @GetMapping
    public ApiResponse<UserDto> getCurrentUser(@AuthenticationPrincipal Long userId) {
        return ApiResponse.ok(service.getUser(userId));
    }

    @PatchMapping
    public ApiResponse<UserDto> updateCurrentUser(@AuthenticationPrincipal Long userId,
                                                  @RequestBody @Valid UpdateUserRequest request) {
        return ApiResponse.ok(service.updateUser(userId, request));
    }

    @PutMapping("/password")
    public ResponseEntity<Void> updatePassword(@AuthenticationPrincipal Long userId,
                                               @RequestBody @Valid UpdatePasswordRequest r) {
        service.changePassword(userId, r);
        return cookies.signedIn(authService.startSession(userId));
    }

    @DeleteMapping
    public ResponseEntity<Void> deleteCurrentUser(@AuthenticationPrincipal Long userId) {
        service.deleteUser(userId);
        return cookies.signedOut();
    }
}