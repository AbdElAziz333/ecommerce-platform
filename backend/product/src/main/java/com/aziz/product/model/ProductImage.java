package com.aziz.product.model;

import jakarta.persistence.*;
import lombok.*;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.Instant;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@EntityListeners(AuditingEntityListener.class)
public class ProductImage {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    private Long variantId;   // null = shown for the whole product; otherwise only when that variant is selected

    @Column(nullable = false, unique = true, updatable = false) private String storageKey;
    @Column(nullable = false) private String contentType;
    @Column(nullable = false) private long sizeBytes;
    @Column(nullable = false) private int sortOrder;

    @Setter
    @Column(name = "is_primary", nullable = false)
    private boolean primary;

    @CreatedDate @Column(nullable = false, updatable = false)
    private Instant createdAt;

    public ProductImage(Product product, Long variantId, String storageKey, String contentType,
                        long sizeBytes, int sortOrder, boolean primary) {
        this.product = product;
        this.variantId = variantId;
        this.storageKey = storageKey;
        this.contentType = contentType;
        this.sizeBytes = sizeBytes;
        this.sortOrder = sortOrder;
        this.primary = primary;
    }
}