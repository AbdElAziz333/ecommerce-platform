package com.aziz.order.dto.response;

import java.math.BigDecimal;
import java.util.List;

public record CartDto(
        List<CartItemDto> items,
        int itemCount,
        BigDecimal subtotal
) {
    public static final CartDto EMPTY = new CartDto(List.of(), 0, BigDecimal.ZERO);

    public static CartDto of(List<CartItemDto> items) {
        if (items.isEmpty()) {
            return EMPTY;
        }

        int count = items.stream().mapToInt(CartItemDto::quantity).sum();
        BigDecimal subtotal = items.stream().map(CartItemDto::lineTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new CartDto(List.copyOf(items), count, subtotal);
    }
}