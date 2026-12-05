package com.aziz.product.controller;

import com.aziz.product.dto.response.ProductDto;
import com.aziz.product.service.ProductService;
import com.aziz.product.util.ApiResponse;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/products")
@RequiredArgsConstructor
public class ProductController {
    private final ProductService service;

    @GetMapping
    public ApiResponse<List<ProductDto>> getProducts(@RequestParam(defaultValue = "0") @Min(0) int page) {
        return ApiResponse.ok(service.getProducts(page));
    }

    @GetMapping("/{slug}")
    public ApiResponse<ProductDto> getProductBySlug(@PathVariable String slug) {
        return ApiResponse.ok(service.getProductBySlug(slug));
    }
}