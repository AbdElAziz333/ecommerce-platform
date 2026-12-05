package com.aziz.product.repository;

import com.aziz.product.model.ProductVariant;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface ProductVariantRepository extends JpaRepository<ProductVariant, Long> {
    boolean existsBySkuAndIdNot(String sku, Long id);

    @Query("select v.sku from ProductVariant v where v.sku in :skus")
    List<String> findExistingSkus(@Param("skus") Collection<String> skus);

    @EntityGraph(attributePaths = "product")
    List<ProductVariant> findAllByIdIn(Collection<Long> ids);

    // version is bumped by hand so a concurrent edit can't overwrite a reservation with stale stock
    @Modifying
    @Query("""
           update ProductVariant v set v.stockQuantity = v.stockQuantity - :qty, v.version = v.version + 1
           where v.id = :id and v.stockQuantity >= :qty
           """)
    int decrementStock(@Param("id") Long id, @Param("qty") int qty);

    @Modifying
    @Query("update ProductVariant v set v.stockQuantity = v.stockQuantity + :qty, v.version = v.version + 1 where v.id = :id")
    int incrementStock(@Param("id") Long id, @Param("qty") int qty);
}