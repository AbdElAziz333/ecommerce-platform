package com.aziz.order.dto.response;

import java.math.BigDecimal;
import java.util.Map;

public record CartItemDto(
        Long variantId,
        Long productId,
        String name,
        String slug,
        String imageUrl,
        String sku,
        Map<String, String> options,
        int quantity,
        BigDecimal unitPrice,
        BigDecimal lineTotal,
        int availableStock,
        boolean inStock
) {
    public static CartItemDto of(VariantInfo v, int quantity) {
        return new CartItemDto(v.variantId(), v.productId(), v.productName(), v.slug(), v.imageUrl(), v.sku(),
                v.options(), quantity, v.price(), v.price().multiply(BigDecimal.valueOf(quantity)),
                v.stockQuantity(), v.stockQuantity() >= quantity);
    }
}