package com.aziz.order.dto.response;

import com.aziz.order.model.OrderItem;

import java.math.BigDecimal;
import java.util.Map;

public record OrderItemDto(Long variantId, Long productId, String productName, String sku,
                           Map<String, String> options, int quantity,
                           BigDecimal unitPrice, BigDecimal lineTotal) {
    public static OrderItemDto from(OrderItem i) {
        return new OrderItemDto(i.getVariantId(), i.getProductId(), i.getProductName(), i.getSku(),
                i.getOptions(), i.getQuantity(), i.getUnitPrice(), i.lineTotal());
    }
}