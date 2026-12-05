package com.aziz.product.dto.response;

import com.aziz.product.model.ProductVariant;

import java.math.BigDecimal;
import java.util.Map;

public record VariantDto(Long id, String sku, BigDecimal price, int stockQuantity, Map<String, String> optionValues) {
    public static VariantDto from(ProductVariant v) {
        return new VariantDto(v.getId(), v.getSku(), v.getPrice(), v.getStockQuantity(), v.getOptionValues());
    }
}