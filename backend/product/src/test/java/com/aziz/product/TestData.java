package com.aziz.product;

import com.aziz.product.dto.request.CreateProductRequest;
import com.aziz.product.dto.request.VariantRequest;
import com.aziz.product.dto.response.ProductDto;
import com.aziz.product.dto.response.VariantDto;
import com.aziz.product.model.*;
import com.aziz.product.util.exceptions.ApiException;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

public final class TestData {
    private TestData() {}

    public static Map<String, String> opts(String... kv) {
        Map<String, String> m = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) m.put(kv[i], kv[i + 1]);
        return m;
    }

    public static ProductVariant createVariant(Long id, String sku, String price, int stock, Map<String, String> options) {
        ProductVariant v = new ProductVariant(sku, new BigDecimal(price), stock, options);
        if (id != null) ReflectionTestUtils.setField(v, "id", id);
        return v;
    }

    public static Product createProduct(Long id, String name, ProductVariant... variants) {
        Product p = new Product("slug-" + (id != null ? id : UUID.randomUUID()), name, "description", "short");
        if (id != null) ReflectionTestUtils.setField(p, "id", id);
        for (ProductVariant v : variants) p.addVariant(v);
        return p;
    }

    public static ProductImage createImage(Long id, Product product, Long variantId, String key, boolean primary, int sortOrder) {
        ProductImage i = new ProductImage(product, variantId, key, "image/png", 100, sortOrder, primary);
        if (id != null) ReflectionTestUtils.setField(i, "id", id);
        product.getImages().add(i);
        return i;
    }

    public static VariantRequest createVariantRequest(String sku, String price, int stock, Map<String, String> options) {
        return new VariantRequest(sku, new BigDecimal(price), stock, options);
    }

    public static CreateProductRequest createProductRequest(String name, VariantRequest... variants) {
        return new CreateProductRequest(name, "A description", "Short", List.of(variants));
    }

    public static ProductDto createProductDto() {
        return new ProductDto(1L, "Blue T-Shirt", "Soft cotton", "Cotton tee", "blue-t-shirt-1a2b3c4d",
                new BigDecimal("19.99"),
                List.of(new VariantDto(10L, "TS-BLU-M", new BigDecimal("19.99"), 10, Map.of("size", "M"))),
                List.of(), Instant.parse("2026-01-01T00:00:00Z"));
    }

    public static byte[] png(int w, int h) {
        return encode("png", BufferedImage.TYPE_INT_ARGB, w, h);
    }

    public static byte[] jpeg(int w, int h) {
        return encode("jpg", BufferedImage.TYPE_INT_RGB, w, h);
    }

    private static byte[] encode(String format, int type, int w, int h) {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(new BufferedImage(w, h, type), format, out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static void assertApi(HttpStatus status, String messagePart, ThrowingCallable call) {
        assertThatThrownBy(call).isInstanceOfSatisfying(ApiException.class, e -> {
            assertThat(e.getStatus()).isEqualTo(status);
            assertThat(e.getMessage()).contains(messagePart);
        });
    }
}