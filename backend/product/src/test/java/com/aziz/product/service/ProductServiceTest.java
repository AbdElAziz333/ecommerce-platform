package com.aziz.product.service;

import com.aziz.product.dto.request.UpdateProductRequest;
import com.aziz.product.dto.request.UpdateVariantRequest;
import com.aziz.product.dto.response.ProductDto;
import com.aziz.product.model.*;
import com.aziz.product.repository.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static com.aziz.product.TestData.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.http.HttpStatus.*;

@ExtendWith(MockitoExtension.class)
class ProductServiceTest {

    @Mock
    ProductRepository repository;

    @Mock
    ProductVariantRepository variantRepository;

    @Mock
    ProductImageService imageService;

    @Mock
    ImageStorage storage;

    @InjectMocks
    ProductService service;

    private Product twoVariants() {
        Product p = createProduct(1L, "Shirt",
                createVariant(10L, "SKU-R", "10.00", 5, opts("color", "red")),
                createVariant(11L, "SKU-B", "12.00", 3, opts("color", "blue")));
        when(repository.findById(1L)).thenReturn(Optional.of(p));
        return p;
    }

    @Test
    void getProducts_usesPageSize100AndStableSort() {
        when(repository.findAll(any(Pageable.class))).thenReturn(new PageImpl<>(List.of(createProduct(1L, "A"))));

        assertThat(service.getProducts(2)).hasSize(1);

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(repository).findAll(pageable.capture());
        assertThat(pageable.getValue().getPageNumber()).isEqualTo(2);
        assertThat(pageable.getValue().getPageSize()).isEqualTo(100);
        assertThat(pageable.getValue().getSort()).isEqualTo(Sort.by("createdAt", "id"));
    }

    @Test
    void getProductBySlug_foundAndNotFound() {
        Product p = createProduct(1L, "A", createVariant(10L, "S", "10.00", 1, opts("a", "b")));
        when(repository.findBySlug("a-slug")).thenReturn(Optional.of(p));
        when(repository.findBySlug("nope")).thenReturn(Optional.empty());

        assertThat(service.getProductBySlug("a-slug").priceFrom()).isEqualByComparingTo("10.00");
        assertApi(NOT_FOUND, "nope", () -> service.getProductBySlug("nope"));
    }

    @Test
    void getProductById_unknownIsNotFound() {
        when(repository.findById(9L)).thenReturn(Optional.empty());
        assertApi(NOT_FOUND, "Product not found: 9", () -> service.getProductById(9L));
    }

    @Test
    void createProduct_savesProductWithVariants() {
        var req = createProductRequest("Blue T-Shirt",
                createVariantRequest("SKU-1", "10.00", 5, opts("size", "M")),
                createVariantRequest("SKU-2", "12.50", 3, opts("size", "L")));
        when(variantRepository.findExistingSkus(List.of("SKU-1", "SKU-2"))).thenReturn(List.of());

        ProductDto dto = service.createProduct(req);

        ArgumentCaptor<Product> saved = ArgumentCaptor.forClass(Product.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getSlug()).matches("blue-t-shirt-[0-9a-f]{8}");
        assertThat(saved.getValue().getVariants()).extracting(ProductVariant::getSku).containsExactly("SKU-1", "SKU-2");
        assertThat(saved.getValue().getVariants()).allSatisfy(v -> assertThat(v.getProduct()).isSameAs(saved.getValue()));
        assertThat(dto.priceFrom()).isEqualByComparingTo("10.00");
    }

    @Test
    void createProduct_rejectsInvalidCombinationsAndSkus() {
        assertApi(BAD_REQUEST, "same options", () -> service.createProduct(createProductRequest("S",
                createVariantRequest("A", "1.00", 1, opts("size", "M")),
                createVariantRequest("B", "1.00", 1, opts("color", "red")))));

        assertApi(BAD_REQUEST, "Duplicate variant combination", () -> service.createProduct(createProductRequest("S",
                createVariantRequest("A", "1.00", 1, opts("size", "M")),
                createVariantRequest("B", "1.00", 1, opts("size", "M")))));

        assertApi(CONFLICT, "Duplicate SKU in request", () -> service.createProduct(createProductRequest("S",
                createVariantRequest("SAME", "1.00", 1, opts("size", "M")),
                createVariantRequest("SAME", "1.00", 1, opts("size", "L")))));
        verifyNoInteractions(variantRepository);   // in-request duplicate never reaches the DB

        when(variantRepository.findExistingSkus(List.of("TAKEN"))).thenReturn(List.of("TAKEN"));
        assertApi(CONFLICT, "SKU already exists: TAKEN", () -> service.createProduct(createProductRequest("S",
                createVariantRequest("TAKEN", "1.00", 1, opts("size", "M")))));

        verify(repository, never()).save(any());
    }

    @Test
    void updateProduct_isPartial() {
        Product p = twoVariants();

        service.updateProduct(1L, new UpdateProductRequest(null, "New description", null));

        assertThat(p.getName()).isEqualTo("Shirt");
        assertThat(p.getDescription()).isEqualTo("New description");
        assertThat(p.getShortDescription()).isEqualTo("short");
    }

    @Test
    void deleteProduct_deletesAndSchedulesFileCleanup() {
        Product p = twoVariants();
        createImage(1L, p, null, "k1", true, 0);
        createImage(2L, p, null, "k2", false, 1);

        service.deleteProduct(1L);

        verify(repository).delete(p);
        verify(imageService).deleteFilesAfterCommit(List.of("k1", "k2"));
    }

    @Test
    void deleteProduct_unknownIsNotFound() {
        when(repository.findById(9L)).thenReturn(Optional.empty());
        assertApi(NOT_FOUND, "9", () -> service.deleteProduct(9L));
        verify(repository, never()).delete(any());
    }

    @Test
    void addVariant_appendsVariant() {
        Product p = twoVariants();
        when(variantRepository.findExistingSkus(List.of("SKU-G"))).thenReturn(List.of());

        ProductDto dto = service.addVariant(1L, createVariantRequest("SKU-G", "9.00", 2, opts("color", "green")));

        assertThat(p.getVariants()).hasSize(3);
        assertThat(dto.priceFrom()).isEqualByComparingTo("9.00");
    }

    @Test
    void addVariant_rejectsDuplicatesMismatchesAndTakenSkus() {
        Product p = twoVariants();

        assertApi(BAD_REQUEST, "Duplicate variant combination",
                () -> service.addVariant(1L, createVariantRequest("X", "1.00", 1, opts("color", "red"))));
        assertApi(BAD_REQUEST, "same options",
                () -> service.addVariant(1L, createVariantRequest("X", "1.00", 1, opts("size", "M"))));

        when(variantRepository.findExistingSkus(List.of("SKU-R"))).thenReturn(List.of("SKU-R"));
        assertApi(CONFLICT, "SKU already exists: SKU-R",
                () -> service.addVariant(1L, createVariantRequest("SKU-R", "1.00", 1, opts("color", "green"))));

        assertThat(p.getVariants()).hasSize(2);
    }

    @Test
    void updateVariant_priceAndStockOnlySkipsSkuAndOptionChecks() {
        Product p = twoVariants();

        service.updateVariant(1L, 10L, new UpdateVariantRequest(null, new BigDecimal("11.00"), 8, null));

        ProductVariant v = p.getVariants().get(0);
        assertThat(v.getSku()).isEqualTo("SKU-R");
        assertThat(v.getPrice()).isEqualByComparingTo("11.00");
        assertThat(v.getStockQuantity()).isEqualTo(8);
        verifyNoInteractions(variantRepository);
    }

    @Test
    void updateVariant_skuRules() {
        Product p = twoVariants();
        when(variantRepository.existsBySkuAndIdNot("TAKEN", 10L)).thenReturn(true);
        when(variantRepository.existsBySkuAndIdNot("NEW", 10L)).thenReturn(false);

        assertApi(CONFLICT, "SKU already exists: TAKEN",
                () -> service.updateVariant(1L, 10L, new UpdateVariantRequest("TAKEN", null, null, null)));
        service.updateVariant(1L, 10L, new UpdateVariantRequest("NEW", null, null, null));

        assertThat(p.getVariants().get(0).getSku()).isEqualTo("NEW");
    }

    @Test
    void updateVariant_optionRules() {
        Product p = twoVariants();

        assertApi(BAD_REQUEST, "Duplicate variant combination",
                () -> service.updateVariant(1L, 10L, new UpdateVariantRequest(null, null, null, opts("color", "blue"))));
        assertApi(BAD_REQUEST, "same options",
                () -> service.updateVariant(1L, 10L, new UpdateVariantRequest(null, null, null, opts("size", "M"))));

        service.updateVariant(1L, 10L, new UpdateVariantRequest(null, null, null, opts("color", "red")));   // own combo is fine
        assertThat(p.getVariants().get(0).getOptionValues()).containsEntry("color", "red");
    }

    @Test
    void updateVariant_unknownVariantIsNotFound() {
        twoVariants();
        assertApi(NOT_FOUND, "Variant not found: 99",
                () -> service.updateVariant(1L, 99L, new UpdateVariantRequest(null, BigDecimal.ONE, null, null)));
    }

    @Test
    void deleteVariant_removesTheVariant() {
        Product p = twoVariants();

        service.deleteVariant(1L, 10L);

        assertThat(p.getVariants()).extracting(ProductVariant::getId).containsExactly(11L);
        verify(imageService).deleteFilesAfterCommit(List.of());
    }

    @Test
    void deleteVariant_removesItsImagesAndSchedulesFileDeletion() {
        Product p = twoVariants();
        createImage(1L, p, 10L, "own.png", false, 0);
        createImage(2L, p, 11L, "other.png", false, 1);
        createImage(3L, p, null, "shared.png", true, 2);

        service.deleteVariant(1L, 10L);

        assertThat(p.getImages()).extracting(ProductImage::getStorageKey).containsExactly("other.png", "shared.png");
        verify(imageService).deleteFilesAfterCommit(List.of("own.png"));
    }

    @Test
    void deleteVariant_promotesAnotherImageWhenItsImageWasPrimary() {
        Product p = twoVariants();
        createImage(1L, p, 10L, "own.png", true, 0);
        ProductImage next = createImage(2L, p, null, "shared.png", false, 1);

        service.deleteVariant(1L, 10L);

        assertThat(next.isPrimary()).isTrue();
    }

    @Test
    void deleteVariant_refusesLastVariantAndUnknownVariant() {
        Product p = createProduct(1L, "Shirt", createVariant(10L, "SKU-R", "10.00", 5, opts("color", "red")));
        when(repository.findById(1L)).thenReturn(Optional.of(p));

        assertApi(BAD_REQUEST, "at least one variant", () -> service.deleteVariant(1L, 10L));
        assertApi(NOT_FOUND, "Variant not found: 99", () -> service.deleteVariant(1L, 99L));
        assertThat(p.getVariants()).hasSize(1);
    }
}