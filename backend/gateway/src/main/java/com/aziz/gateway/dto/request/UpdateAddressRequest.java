package com.aziz.gateway.dto.request;

import com.aziz.gateway.util.validation.NotBlankIfPresent;
import com.aziz.gateway.util.enums.City;
import jakarta.validation.constraints.Size;

public record UpdateAddressRequest(
        @NotBlankIfPresent @Size(max = 150) String streetLine,
        @NotBlankIfPresent @Size(max = 50) String label,
        City city,
        @NotBlankIfPresent @Size(max = 100) String state,
        @NotBlankIfPresent @Size(max = 20) String postalCode,
        Boolean defaultShipping
) {}