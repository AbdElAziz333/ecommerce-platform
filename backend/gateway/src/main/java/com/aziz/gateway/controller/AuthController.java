package com.aziz.gateway.controller;

import com.aziz.gateway.dto.request.SignupRequest;
import com.aziz.gateway.dto.request.LoginRequest;
import com.aziz.gateway.dto.response.AuthSession;
import com.aziz.gateway.dto.response.UserDto;
import com.aziz.gateway.service.AuthCookieService;
import com.aziz.gateway.service.AuthService;
import com.aziz.gateway.util.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {
    private final AuthService service;
    private final AuthCookieService cookies;

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<UserDto>> login(@RequestBody @Valid LoginRequest r) {
        return session(HttpStatus.OK, service.login(r));
    }

    @PostMapping("/signup")
    public ResponseEntity<ApiResponse<UserDto>> signup(@RequestBody @Valid SignupRequest r) {
        return session(HttpStatus.CREATED, service.signup(r));
    }

    @PostMapping("/refresh")
    public ResponseEntity<Void> refresh(HttpServletRequest request) {
        return cookies.signedIn(service.refreshToken(cookies.readRefreshToken(request)));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletRequest request) {
        service.logout(cookies.readRefreshToken(request));
        return cookies.signedOut();
    }

    private ResponseEntity<ApiResponse<UserDto>> session(HttpStatus status, AuthSession s) {
        return ResponseEntity.status(status)
                .headers(cookies.authHeaders(s.tokens()))
                .body(ApiResponse.ok(s.user()));
    }
}