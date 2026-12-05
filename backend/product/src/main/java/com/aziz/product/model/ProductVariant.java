package com.aziz.product.model;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
public class ProductVariant {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Version
    private Long version;   // guards concurrent stock updates

    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Column(nullable = false, unique = true)                private String sku;
    @Column(nullable = false, precision = 12, scale = 2)    private BigDecimal price;
    @Column(nullable = false)                               private int stockQuantity;

    @JdbcTypeCode(SqlTypes.JSON) @Column(nullable = false)
    private Map<String, String> optionValues;

    public ProductVariant(String sku, BigDecimal price, int stockQuantity, Map<String, String> optionValues) {
        this.sku = sku;
        this.price = price;
        this.stockQuantity = stockQuantity;
        this.optionValues = new HashMap<>(optionValues);
    }

    /** null arguments are left unchanged (PATCH semantics). */
    public void update(String sku, BigDecimal price, Integer stockQuantity, Map<String, String> optionValues) {
        this.sku = Objects.requireNonNullElse(sku, this.sku);
        this.price = Objects.requireNonNullElse(price, this.price);
        this.stockQuantity = Objects.requireNonNullElse(stockQuantity, this.stockQuantity);
        if (optionValues != null) this.optionValues = new HashMap<>(optionValues);
    }

    void attachTo(Product product) { this.product = product; }
}