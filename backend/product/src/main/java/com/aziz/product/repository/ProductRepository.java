package com.aziz.product.repository;

import com.aziz.product.model.Product;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Long> {
    @EntityGraph(attributePaths = "variants")
    Optional<Product> findBySlug(String slug);

    @Override @EntityGraph(attributePaths = "variants")
    Optional<Product> findById(Long id);
}