package com.aziz.product.repository;

import com.aziz.product.model.ProductImage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

public interface ProductImageRepository extends JpaRepository<ProductImage, Long> {
    int countByProductId(Long productId);
    Optional<ProductImage> findByIdAndProductId(Long id, Long productId);
    Optional<ProductImage> findFirstByProductIdOrderBySortOrderAsc(Long productId);
    Optional<ProductImage> findByProductIdAndPrimaryTrue(Long productId);

    @Query("select coalesce(max(i.sortOrder), -1) from ProductImage i where i.product.id = :productId")
    int findMaxSortOrder(@Param("productId") Long productId);
}