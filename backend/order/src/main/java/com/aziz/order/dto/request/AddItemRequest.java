package com.aziz.order.dto.request;

import com.aziz.order.model.Cart;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record AddItemRequest(@NotNull Long variantId, @NotNull @Min(1) @Max(Cart.MAX_QUANTITY) Integer quantity) {}