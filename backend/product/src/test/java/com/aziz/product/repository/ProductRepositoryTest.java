package com.aziz.product.repository;

import com.aziz.product.TestcontainersConfig;
import com.aziz.product.model.*;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.UUID;

import static com.aziz.product.TestData.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(TestcontainersConfig.class)
class ProductRepositoryTest {

    @Autowired
    ProductRepository products;

    @Autowired
    ProductImageRepository images;

    @Autowired
    EntityManager em;

    private Product persist(Product p) {
        em.persist(p);
        em.flush();
        em.clear();
        return p;
    }

    private static void addImage(Product p, int sortOrder, boolean primary) {
        p.getImages().add(new ProductImage(p, null, "k-" + UUID.randomUUID(), "image/png", 10, sortOrder, primary));
    }

    @Test
    void roundTripsAuditFieldsAndJsonOptions() {
        Product saved = persist(createProduct(null, "Shirt",
                createVariant(null, "SKU-1", "19.99", 5, opts("size", "M", "color", "red"))));

        Product loaded = products.findById(saved.getId()).orElseThrow();

        assertThat(loaded.getCreatedAt()).isNotNull();
        assertThat(loaded.getUpdatedAt()).isNotNull();
        assertThat(loaded.getVariants()).singleElement().satisfies(v -> {
            assertThat(v.getOptionValues()).containsEntry("size", "M").containsEntry("color", "red");
            assertThat(v.getPrice()).isEqualByComparingTo("19.99");
        });
    }

    @Test
    void findByIdAndFindBySlugFetchVariantsEagerly() {
        Product saved = persist(createProduct(null, "Shirt", createVariant(null, "SKU-1", "10.00", 1, opts("a", "b"))));
        var util = em.getEntityManagerFactory().getPersistenceUnitUtil();

        assertThat(util.isLoaded(products.findById(saved.getId()).orElseThrow(), "variants")).isTrue();
        em.clear();
        assertThat(util.isLoaded(products.findBySlug(saved.getSlug()).orElseThrow(), "variants")).isTrue();
        assertThat(products.findBySlug("nope")).isEmpty();
    }

    @Test
    void slugIsUnique() {
        persist(new Product("same-slug", "A", "d", "s"));

        assertThatThrownBy(() -> products.saveAndFlush(new Product("same-slug", "B", "d", "s")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void deletingProductCascadesToVariantsAndImages() {
        Product p = createProduct(null, "Shirt", createVariant(null, "SKU-1", "10.00", 1, opts("a", "b")));
        addImage(p, 0, true);
        persist(p);

        products.deleteById(p.getId());
        products.flush();

        assertThat(em.createQuery("select count(v) from ProductVariant v", Long.class).getSingleResult()).isZero();
        assertThat(em.createQuery("select count(i) from ProductImage i", Long.class).getSingleResult()).isZero();
    }

    @Test
    void imageQueries() {
        Product p = createProduct(null, "Shirt", createVariant(null, "SKU-1", "10.00", 1, opts("a", "b")));
        addImage(p, 0, true);
        addImage(p, 3, false);
        persist(p);
        Product other = persist(createProduct(null, "Other", createVariant(null, "SKU-2", "10.00", 1, opts("a", "b"))));

        assertThat(images.countByProductId(p.getId())).isEqualTo(2);
        assertThat(images.countByProductId(other.getId())).isZero();
        assertThat(images.findMaxSortOrder(p.getId())).isEqualTo(3);
        assertThat(images.findMaxSortOrder(other.getId())).isEqualTo(-1);
        assertThat(images.findFirstByProductIdOrderBySortOrderAsc(p.getId())).get()
                .extracting(ProductImage::getSortOrder).isEqualTo(0);

        ProductImage primary = images.findByProductIdAndPrimaryTrue(p.getId()).orElseThrow();
        assertThat(images.findByIdAndProductId(primary.getId(), p.getId())).isPresent();
        assertThat(images.findByIdAndProductId(primary.getId(), other.getId())).isEmpty();
    }

    @Test
    void storageKeyIsUnique() {
        Product p = createProduct(null, "Shirt", createVariant(null, "SKU-1", "10.00", 1, opts("a", "b")));
        p.getImages().add(new ProductImage(p, null, "dup-key", "image/png", 1, 0, true));
        persist(p);
        Product managed = products.findById(p.getId()).orElseThrow();

        assertThatThrownBy(() -> {
            managed.getImages().add(new ProductImage(managed, null, "dup-key", "image/png", 1, 1, false));
            products.saveAndFlush(managed);
        }).isInstanceOf(DataIntegrityViolationException.class);
    }
}