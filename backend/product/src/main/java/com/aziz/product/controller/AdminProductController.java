package com.aziz.product.controller;

import com.aziz.product.dto.request.CreateProductRequest;
import com.aziz.product.dto.request.UpdateProductRequest;
import com.aziz.product.dto.request.UpdateVariantRequest;
import com.aziz.product.dto.request.VariantRequest;
import com.aziz.product.dto.response.ProductDto;
import com.aziz.product.service.ProductService;
import com.aziz.product.util.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/admin/products")
@RequiredArgsConstructor
public class AdminProductController {
    private final ProductService service;

    @GetMapping("/{id}")
    public ApiResponse<ProductDto> getProductById(@PathVariable Long id) {
        return ApiResponse.ok(service.getProductById(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<ProductDto> createProduct(@RequestBody @Valid CreateProductRequest request) {
        return ApiResponse.ok(service.createProduct(request));
    }

    @PatchMapping("/{id}")
    public ApiResponse<ProductDto> updateProduct(@PathVariable Long id,
                                                 @RequestBody @Valid UpdateProductRequest request) {
        return ApiResponse.ok(service.updateProduct(id, request));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteProduct(@PathVariable Long id) {
        service.deleteProduct(id);
    }

    @PostMapping("/{id}/variants")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<ProductDto> addVariant(@PathVariable Long id, @RequestBody @Valid VariantRequest request) {
        return ApiResponse.ok(service.addVariant(id, request));
    }

    @PatchMapping("/{id}/variants/{variantId}")
    public ApiResponse<ProductDto> updateVariant(@PathVariable Long id, @PathVariable Long variantId,
                                                 @RequestBody @Valid UpdateVariantRequest request) {
        return ApiResponse.ok(service.updateVariant(id, variantId, request));
    }

    @DeleteMapping("/{id}/variants/{variantId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteVariant(@PathVariable Long id, @PathVariable Long variantId) {
        service.deleteVariant(id, variantId);
    }
}