package com.aziz.product.dto.request;

import com.aziz.product.util.validation.NotBlankIfPresent;
import jakarta.validation.constraints.Size;

public record UpdateProductRequest(
        @NotBlankIfPresent @Size(max = 255) String name,
        @NotBlankIfPresent @Size(max = 10_000) String description,
        @NotBlankIfPresent @Size(max = 1_000) String shortDescription
) {}