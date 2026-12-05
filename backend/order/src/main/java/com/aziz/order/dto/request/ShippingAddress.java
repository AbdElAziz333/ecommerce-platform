package com.aziz.order.dto.request;

import com.aziz.order.util.enums.City;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Embeddable
public record ShippingAddress(
        @NotBlank @Size(max = 150) String streetLine,
        @NotNull @Enumerated(EnumType.STRING) City city,
        @NotBlank @Size(max = 100) String state,
        @NotBlank @Size(max = 20) String postalCode
) {}