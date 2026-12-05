package com.aziz.product.dto.response;

import com.aziz.product.model.Product;
import com.aziz.product.model.ProductVariant;

import java.math.BigDecimal;
import java.util.Map;

public record VariantInfo(Long variantId, Long productId, String productName, String slug, String imageUrl,
                          String sku, BigDecimal price, int stockQuantity, Map<String, String> options) {
    public static VariantInfo from(ProductVariant v, String imageUrl) {
        Product p = v.getProduct();
        return new VariantInfo(v.getId(), p.getId(), p.getName(), p.getSlug(), imageUrl,
                v.getSku(), v.getPrice(), v.getStockQuantity(), v.getOptionValues());
    }
}