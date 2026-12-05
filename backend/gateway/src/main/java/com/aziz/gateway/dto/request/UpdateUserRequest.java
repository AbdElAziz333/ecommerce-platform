package com.aziz.gateway.dto.request;

import com.aziz.gateway.util.validation.NotBlankIfPresent;
import com.aziz.gateway.util.validation.Phone;
import com.aziz.gateway.util.enums.Language;
import jakarta.validation.constraints.Size;

public record UpdateUserRequest(
        @NotBlankIfPresent @Size(max = 30) String firstName,
        @NotBlankIfPresent @Size(max = 30) String lastName,
        @Phone String phoneNumber,
        Language preferredLanguage
) {}