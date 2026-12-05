package com.aziz.gateway.model;

import com.aziz.gateway.util.enums.Language;
import com.aziz.gateway.util.enums.Role;
import jakarta.persistence.*;
import lombok.*;

import java.util.Locale;
import java.util.Objects;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "users")
public class User extends Auditable {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 30)
    private String firstName;

    @Column(nullable = false, length = 30)
    private String lastName;

    @Column(nullable = false, updatable = false, unique = true)
    private String email;

    @Column(nullable = false)
    private String password;

    @Column(nullable = false, length = 20)
    private String phoneNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Language preferredLanguage;

    public static User register(String firstName, String lastName, String email,
                                String passwordHash, String phoneNumber) {
        User u = new User();
        u.firstName = firstName;
        u.lastName = lastName;
        u.email = normalizeEmail(email);
        u.password = passwordHash;
        u.phoneNumber = phoneNumber;
        u.role = Role.CUSTOMER;
        u.preferredLanguage = Language.ARABIC;
        return u;
    }

    public static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    public void updateProfile(String firstName, String lastName, String phoneNumber, Language language) {
        this.firstName = Objects.requireNonNullElse(firstName, this.firstName);
        this.lastName = Objects.requireNonNullElse(lastName, this.lastName);
        this.phoneNumber = Objects.requireNonNullElse(phoneNumber, this.phoneNumber);
        this.preferredLanguage = Objects.requireNonNullElse(language, this.preferredLanguage);
    }

    public void changePassword(String passwordHash) {
        this.password = passwordHash;
    }

    public void makeAdmin() {
        this.role = Role.ADMIN;
    }

    public boolean isAdmin() {
        return role == Role.ADMIN;
    }
}