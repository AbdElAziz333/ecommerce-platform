package com.aziz.product.service;

import com.aziz.product.dto.request.CreateProductRequest;
import com.aziz.product.dto.request.UpdateVariantRequest;
import com.aziz.product.dto.request.VariantRequest;
import com.aziz.product.dto.response.ProductDto;
import com.aziz.product.dto.request.UpdateProductRequest;
import com.aziz.product.model.Product;
import com.aziz.product.model.ProductImage;
import com.aziz.product.model.ProductVariant;
import com.aziz.product.repository.ProductRepository;
import com.aziz.product.repository.ProductVariantRepository;
import com.aziz.product.util.Slugs;
import com.aziz.product.util.exceptions.ApiException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ProductService {
    private static final int PAGE_SIZE = 100;

    private final ProductRepository repository;
    private final ProductVariantRepository variantRepository;
    private final ProductImageService imageService;
    private final ImageStorage storage;

    @Transactional(readOnly = true)
    public List<ProductDto> getProducts(int page) {
        return repository.findAll(PageRequest.of(page, PAGE_SIZE, Sort.by("createdAt", "id")))
                .map(this::dto).toList();
    }

    @Transactional(readOnly = true)
    public ProductDto getProductBySlug(String slug) {
        return repository.findBySlug(slug).map(this::dto)
                .orElseThrow(() -> ApiException.notFound("Product not found: " + slug));
    }

    @Transactional(readOnly = true)
    public ProductDto getProductById(Long id) { return dto(findProduct(id)); }

    @Transactional
    public ProductDto createProduct(CreateProductRequest r) {
        validateCombinations(r.variants().stream().map(VariantRequest::optionValues).toList());
        validateNewSkus(r.variants().stream().map(VariantRequest::sku).toList());

        Product product = new Product(Slugs.from(r.name()), r.name(), r.description(), r.shortDescription());
        r.variants().forEach(v -> product.addVariant(v.toEntity()));
        repository.save(product);

        log.info("Product {} created", product.getId());
        return dto(product);
    }

    @Transactional
    public ProductDto updateProduct(Long id, UpdateProductRequest r) {
        Product product = findProduct(id);
        product.update(r.name(), r.description(), r.shortDescription());
        return dto(product);
    }

    @Transactional
    public void deleteProduct(Long id) {
        Product product = findProduct(id);
        List<String> keys = product.getImages().stream().map(ProductImage::getStorageKey).toList();
        repository.delete(product);
        imageService.deleteFilesAfterCommit(keys);
        log.info("Product {} deleted", id);
    }

    @Transactional
    public ProductDto addVariant(Long productId, VariantRequest r) {
        Product product = findProduct(productId);
        validateCombinationsWith(product, null, r.optionValues());
        validateNewSkus(List.of(r.sku()));

        product.addVariant(r.toEntity());
        repository.flush();   // assigns the new variant's id so the response contains it
        return dto(product);
    }

    @Transactional
    public ProductDto updateVariant(Long productId, Long variantId, UpdateVariantRequest r) {
        Product product = findProduct(productId);
        ProductVariant variant = findVariant(product, variantId);

        if (r.sku() != null && variantRepository.existsBySkuAndIdNot(r.sku(), variantId)) {
            throw ApiException.conflict("SKU already exists: " + r.sku());
        }
        
        if (r.optionValues() != null) {
            validateCombinationsWith(product, variantId, r.optionValues());
        }

        variant.update(r.sku(), r.price(), r.stockQuantity(), r.optionValues());
        return dto(product);
    }

    @Transactional
    public void deleteVariant(Long productId, Long variantId) {
        Product product = findProduct(productId);
        ProductVariant variant = findVariant(product, variantId);

        if (product.getVariants().size() == 1) {
            throw ApiException.badRequest("A product must keep at least one variant");
        }

        List<ProductImage> variantImages = product.getImages().stream()
                .filter(i -> variantId.equals(i.getVariantId())).toList();
        boolean primaryRemoved = variantImages.stream().anyMatch(ProductImage::isPrimary);
        List<String> keys = variantImages.stream().map(ProductImage::getStorageKey).toList();

        product.removeVariant(variant);
        product.getImages().removeAll(variantImages);   // orphanRemoval deletes the rows
        repository.flush();                             // run the DELETEs first: only one primary image is allowed per product

        if (primaryRemoved) {
            product.getImages().stream().findFirst().ifPresent(i -> i.setPrimary(true));   // ordered by sortOrder
        }

        imageService.deleteFilesAfterCommit(keys);
        log.info("Variant {} of product {} deleted", variantId, productId);
    }

    private ProductDto dto(Product p) {
        return ProductDto.from(p, storage::urlFor);
    }

    private Product findProduct(Long id) {
        return repository.findById(id).orElseThrow(() -> ApiException.notFound("Product not found: " + id));
    }

    private static ProductVariant findVariant(Product product, Long variantId) {
        return product.getVariants().stream()
                .filter(v -> v.getId().equals(variantId))
                .findFirst()
                .orElseThrow(() -> ApiException.notFound("Variant not found: " + variantId));
    }

    // the product's other variants plus the new/changed combination (null id = nothing replaced)
    private static void validateCombinationsWith(Product product, Long replacedVariantId, Map<String, String> candidate) {
        List<Map<String, String>> all = product.getVariants().stream()
                .filter(v -> !v.getId().equals(replacedVariantId))
                .map(ProductVariant::getOptionValues)
                .collect(Collectors.toCollection(ArrayList::new));

        all.add(candidate);
        validateCombinations(all);
    }

    // every variant must use the same option names, and no two may share a combination
    private static void validateCombinations(List<Map<String, String>> combinations) {
        Set<String> keys = combinations.get(0).keySet();
        Set<Map<String, String>> seen = new HashSet<>();

        for (Map<String, String> values : combinations) {
            if (!values.keySet().equals(keys)) {
                throw ApiException.badRequest("All variants must use the same options: " + keys);
            }

            if (!seen.add(values)) {
                throw ApiException.badRequest("Duplicate variant combination: " + values);
            }
        }
    }

    // friendly error up front; the UNIQUE constraint is the safety net for races
    private void validateNewSkus(List<String> skus) {
        if (new HashSet<>(skus).size() != skus.size()) {
            throw ApiException.conflict("Duplicate SKU in request");
        }

        List<String> taken = variantRepository.findExistingSkus(skus);

        if (!taken.isEmpty()) {
            throw ApiException.conflict("SKU already exists: " + taken.get(0));
        }
    }
}