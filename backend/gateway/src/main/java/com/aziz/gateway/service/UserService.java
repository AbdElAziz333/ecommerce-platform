package com.aziz.gateway.service;

import com.aziz.gateway.dto.request.UpdatePasswordRequest;
import com.aziz.gateway.dto.response.UserDto;
import com.aziz.gateway.model.User;
import com.aziz.gateway.repository.RefreshTokenRepository;
import com.aziz.gateway.repository.UserRepository;
import com.aziz.gateway.dto.request.UpdateUserRequest;
import com.aziz.gateway.util.exceptions.ApiException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserService {
    private final UserRepository repository;
    private final PasswordEncoder encoder;
    private final RefreshTokenRepository refreshTokens;

    @Transactional(readOnly = true)
    public UserDto getUser(Long id) { return UserDto.from(findOrThrow(id)); }

    @Transactional
    public UserDto updateUser(Long id, UpdateUserRequest r) {
        User user = findOrThrow(id);
        user.updateProfile(r.firstName(), r.lastName(), r.phoneNumber(), r.preferredLanguage());
        return UserDto.from(user);
    }

    @Transactional
    public void changePassword(Long id, UpdatePasswordRequest r) {
        User user = findOrThrow(id);

        if (!encoder.matches(r.currentPassword(), user.getPassword())) {
            // 400 on purpose: a 401 would make the frontend think the session expired
            throw ApiException.badRequest("Current password is incorrect");
        }

        if (encoder.matches(r.newPassword(), user.getPassword())) {
            throw ApiException.badRequest("New password must be different from the current one");
        }

        user.changePassword(encoder.encode(r.newPassword()));
        refreshTokens.deleteAllForUser(id);   // sign out everywhere; the controller re-signs this device in
        log.info("Password changed for user {}", id);
    }

    @Transactional
    public void deleteUser(Long id) {
        User user = findOrThrow(id);

        if (user.isAdmin()) {
            throw ApiException.badRequest("The admin account cannot be deleted");
        }

        repository.delete(user);   // addresses go via ON DELETE CASCADE
        refreshTokens.deleteAllForUser(id);
        log.info("User {} deleted", id);
    }

    private User findOrThrow(Long id) {
        return repository.findById(id).orElseThrow(() -> ApiException.notFound("User not found: " + id));
    }
}