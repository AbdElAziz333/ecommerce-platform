package com.aziz.product.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record StockChange(@NotNull Long variantId, @Min(1) int quantity) {}