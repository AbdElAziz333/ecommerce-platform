package com.aziz.product.dto.response;

import com.aziz.product.model.ProductImage;

import java.util.function.Function;

public record ImageDto(Long id, Long variantId, String url, int sortOrder, boolean primary) {
    public static ImageDto from(ProductImage i, Function<String, String> urlFor) {
        return new ImageDto(i.getId(), i.getVariantId(), urlFor.apply(i.getStorageKey()),
                i.getSortOrder(), i.isPrimary());
    }
}