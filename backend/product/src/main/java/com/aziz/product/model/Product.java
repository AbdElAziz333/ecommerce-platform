package com.aziz.product.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.BatchSize;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
public class Product extends Auditable {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(length = 1000)
    private String shortDescription;
    @Column(nullable = false, unique = true, updatable = false) private String slug;

    @OneToMany(mappedBy = "product", cascade = CascadeType.ALL, orphanRemoval = true)
    @BatchSize(size = 50)   // avoids N+1 when listing products
    private List<ProductVariant> variants = new ArrayList<>();

    @OneToMany(mappedBy = "product", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("sortOrder ASC")
    @BatchSize(size = 50)
    private List<ProductImage> images = new ArrayList<>();

    public Product(String slug, String name, String description, String shortDescription) {
        this.slug = slug;
        this.name = name;
        this.description = description;
        this.shortDescription = shortDescription;
    }

    /** null arguments are left unchanged (PATCH semantics). */
    public void update(String name, String description, String shortDescription) {
        this.name = Objects.requireNonNullElse(name, this.name);
        this.description = Objects.requireNonNullElse(description, this.description);
        this.shortDescription = Objects.requireNonNullElse(shortDescription, this.shortDescription);
    }

    public void addVariant(ProductVariant variant) {
        variants.add(variant);
        variant.attachTo(this);
    }

    public void removeVariant(ProductVariant variant) {
        variants.remove(variant);
    }
}
