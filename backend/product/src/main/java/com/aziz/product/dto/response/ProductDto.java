package com.aziz.product.dto.response;

import com.aziz.product.model.Product;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;

public record ProductDto(Long id, String name, String description, String shortDescription, String slug,
                         BigDecimal priceFrom, List<VariantDto> variants, List<ImageDto> images, Instant createdAt) {
    public static ProductDto from(Product p, Function<String, String> imageUrl) {
        List<VariantDto> variants = p.getVariants().stream().map(VariantDto::from).toList();
        BigDecimal priceFrom = variants.stream().map(VariantDto::price).min(Comparator.naturalOrder()).orElse(null);
        List<ImageDto> images = p.getImages().stream().map(i -> ImageDto.from(i, imageUrl)).toList();
        return new ProductDto(p.getId(), p.getName(), p.getDescription(), p.getShortDescription(),
                p.getSlug(), priceFrom, variants, images, p.getCreatedAt());
    }
}