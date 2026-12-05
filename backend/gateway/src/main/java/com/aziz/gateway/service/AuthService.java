package com.aziz.gateway.service;

import com.aziz.gateway.dto.request.SignupRequest;
import com.aziz.gateway.dto.response.AuthSession;
import com.aziz.gateway.dto.response.AuthTokens;
import com.aziz.gateway.dto.response.UserDto;
import com.aziz.gateway.model.User;
import com.aziz.gateway.repository.RefreshTokenRepository;
import com.aziz.gateway.repository.UserRepository;
import com.aziz.gateway.dto.request.LoginRequest;
import com.aziz.gateway.util.exceptions.ApiException;
import io.jsonwebtoken.Claims;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Slf4j
@Service
public class AuthService {
    private final JwtService jwtService;
    private final RefreshTokenRepository refreshTokens;
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final String dummyHash;

    public AuthService(JwtService jwtService, RefreshTokenRepository refreshTokens,
                       UserRepository users, PasswordEncoder encoder) {
        this.jwtService = jwtService;
        this.refreshTokens = refreshTokens;
        this.users = users;
        this.encoder = encoder;

        // unknown emails still pay for one BCrypt check, so timing doesn't reveal who is registered
        this.dummyHash = encoder.encode("dummy-password");
    }

    public AuthSession login(LoginRequest r) {
        User user = users.findByEmail(User.normalizeEmail(r.email())).orElse(null);
        boolean matches = encoder.matches(r.password(), user == null ? dummyHash : user.getPassword());

        if (user == null || !matches) {
            throw ApiException.badRequest("Invalid email or password");
        }

        log.info("User logged in: {}", user.getId());
        return session(user);
    }

    public AuthSession signup(SignupRequest r) {
        if (users.existsByEmail(User.normalizeEmail(r.email()))) {
            throw ApiException.conflict("User already exists with provided email");
        }

        User user = users.save(User.register(r.firstName(), r.lastName(), r.email(),
                encoder.encode(r.password()), r.phoneNumber()));
        log.info("User registered: {}", user.getId());
        return session(user);
    }

    public AuthTokens refreshToken(String refreshToken) {
        Claims claims = jwtService.parseRefreshToken(refreshToken)
                .orElseThrow(() -> ApiException.unauthorized("Invalid refresh token"));
        Long userId = Long.valueOf(claims.getSubject());

        // atomic: a refresh token can be used exactly once, even with concurrent requests
        if (refreshTokens.consume(claims.getId()).filter(userId::equals).isEmpty()) {
            throw ApiException.unauthorized("Invalid refresh token");
        }

        return startSession(userId);
    }

    public AuthTokens startSession(Long userId) {
        return issueTokens(users.findById(userId)
                .orElseThrow(() -> ApiException.unauthorized("User no longer exists")));
    }

    public void logout(String refreshToken) {
        jwtService.parseRefreshToken(refreshToken).ifPresent(c -> refreshTokens.consume(c.getId()));
    }

    private AuthSession session(User user) {
        return new AuthSession(UserDto.from(user), issueTokens(user));
    }

    private AuthTokens issueTokens(User user) {
        String jti = UUID.randomUUID().toString();
        String refresh = jwtService.generateRefreshToken(user.getId(), jti);
        refreshTokens.save(user.getId(), jti);
        return new AuthTokens(jwtService.generateAccessToken(user.getId(), user.getRole().authority()), refresh);
    }
}