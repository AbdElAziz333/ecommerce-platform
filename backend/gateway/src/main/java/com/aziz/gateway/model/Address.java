package com.aziz.gateway.model;

import com.aziz.gateway.util.enums.City;
import jakarta.persistence.*;
import lombok.*;

import java.util.Objects;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
public class Address extends Auditable {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false, length = 50)
    private String label;

    @Column(nullable = false, length = 150)
    private String streetLine;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private City city;

    @Column(nullable = false, length = 100)
    private String state;

    @Column(nullable = false, length = 20)
    private String postalCode;

    @Column(nullable = false)
    private Boolean defaultShipping;

    public Address(User user, String label, String streetLine, City city,
                   String state, String postalCode, boolean defaultShipping) {
        this.user = user;
        this.label = label;
        this.streetLine = streetLine;
        this.city = city;
        this.state = state;
        this.postalCode = postalCode;
        this.defaultShipping = defaultShipping;
    }

    /** null arguments are left unchanged (PATCH semantics). */
    public void update(String label, String streetLine, City city, String state, String postalCode) {
        this.label = Objects.requireNonNullElse(label, this.label);
        this.streetLine = Objects.requireNonNullElse(streetLine, this.streetLine);
        this.city = Objects.requireNonNullElse(city, this.city);
        this.state = Objects.requireNonNullElse(state, this.state);
        this.postalCode = Objects.requireNonNullElse(postalCode, this.postalCode);
    }

    public void markDefault() { this.defaultShipping = true; }
}