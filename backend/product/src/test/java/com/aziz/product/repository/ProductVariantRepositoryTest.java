package com.aziz.product.repository;

import com.aziz.product.TestcontainersConfig;
import com.aziz.product.model.*;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.List;

import static com.aziz.product.TestData.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(TestcontainersConfig.class)
class ProductVariantRepositoryTest {

    @Autowired
    ProductVariantRepository variants;

    @Autowired
    ProductRepository products;

    @Autowired
    EntityManager em;

    Long v1; // SKU-1, stock 5
    Long v2; // SKU-2, stock 0

    @BeforeEach
    void seed() {
        Product p = createProduct(null, "Shirt",
                createVariant(null, "SKU-1", "10.00", 5, opts("size", "M")),
                createVariant(null, "SKU-2", "12.00", 0, opts("size", "L")));
        products.saveAndFlush(p);
        v1 = p.getVariants().get(0).getId();
        v2 = p.getVariants().get(1).getId();
        em.clear();
    }

    private ProductVariant reload(Long id) {
        em.clear();
        return em.find(ProductVariant.class, id);
    }

    @Test
    void skuIsUnique() {
        Product other = createProduct(null, "Other", createVariant(null, "SKU-1", "1.00", 1, opts("a", "b")));
        assertThatThrownBy(() -> products.saveAndFlush(other)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void skuLookups() {
        assertThat(variants.findExistingSkus(List.of("SKU-1", "SKU-NEW", "SKU-2"))).containsExactlyInAnyOrder("SKU-1", "SKU-2");
        assertThat(variants.findExistingSkus(List.of("SKU-NEW"))).isEmpty();
        assertThat(variants.existsBySkuAndIdNot("SKU-1", v1)).isFalse();
        assertThat(variants.existsBySkuAndIdNot("SKU-1", v2)).isTrue();
    }

    @Test
    void findAllByIdInFetchesTheProduct() {
        List<ProductVariant> found = variants.findAllByIdIn(List.of(v1, v2, 999_999L));

        assertThat(found).hasSize(2);
        assertThat(found).allSatisfy(v ->
                assertThat(em.getEntityManagerFactory().getPersistenceUnitUtil().isLoaded(v, "product")).isTrue());
    }

    @Test
    void decrementStockReducesStockAndBumpsVersion() {
        long versionBefore = reload(v1).getVersion();

        assertThat(variants.decrementStock(v1, 2)).isEqualTo(1);

        ProductVariant after = reload(v1);
        assertThat(after.getStockQuantity()).isEqualTo(3);
        assertThat(after.getVersion()).isEqualTo(versionBefore + 1);
    }

    @Test
    void decrementStockCanTakeTheLastUnitsButNeverGoNegative() {
        assertThat(variants.decrementStock(v1, 6)).isZero();
        assertThat(variants.decrementStock(v2, 1)).isZero();
        assertThat(variants.decrementStock(999_999L, 1)).isZero();
        assertThat(reload(v1).getStockQuantity()).isEqualTo(5);

        assertThat(variants.decrementStock(v1, 5)).isEqualTo(1);
        assertThat(reload(v1).getStockQuantity()).isZero();
    }

    @Test
    void incrementStockAddsAndBumpsVersion() {
        long versionBefore = reload(v2).getVersion();

        assertThat(variants.incrementStock(v2, 4)).isEqualTo(1);

        ProductVariant after = reload(v2);
        assertThat(after.getStockQuantity()).isEqualTo(4);
        assertThat(after.getVersion()).isEqualTo(versionBefore + 1);
    }
}