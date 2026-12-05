package com.aziz.gateway.config;

import com.aziz.gateway.model.User;
import com.aziz.gateway.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Slf4j
@Component
@RequiredArgsConstructor
public class AdminInitializer implements ApplicationRunner {
    private final UserRepository users;
    private final PasswordEncoder encoder;

    @Value("${admin.email:}")
    private String email;

    @Value("${admin.password:}")
    private String password;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (email.isBlank() || password.isBlank()) {
            log.info("ADMIN_EMAIL / ADMIN_PASSWORD not set: skipping admin setup");
            return;
        }

        if (password.length() < 8) {
            throw new IllegalStateException("admin.password must be at least 8 characters");
        }

        String normalized = email.trim().toLowerCase(Locale.ROOT);

        users.findByEmail(normalized).ifPresentOrElse(user -> {
            if (!user.isAdmin()) {
                user.makeAdmin();
                log.warn("User {} promoted to ADMIN", user.getId());
            }
        }, () -> {
            User admin = User.register("Store", "Admin", normalized, encoder.encode(password), "00000000000");
            admin.makeAdmin();
            users.save(admin);
            log.warn("Admin account created for {}", normalized);
        });
    }
}