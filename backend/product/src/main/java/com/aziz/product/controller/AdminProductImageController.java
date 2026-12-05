package com.aziz.product.controller;

import com.aziz.product.dto.response.ImageDto;
import com.aziz.product.service.ProductImageService;
import com.aziz.product.util.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/admin/products/{productId}/images")
@RequiredArgsConstructor
public class AdminProductImageController {
    private final ProductImageService service;

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<ImageDto> upload(@PathVariable Long productId,
                                        @RequestParam(required = false) Long variantId,
                                        @RequestPart("file") MultipartFile file) {
        return ApiResponse.ok(service.upload(productId, variantId, file));
    }

    @PatchMapping("/{imageId}/primary")
    public ApiResponse<ImageDto> setPrimary(@PathVariable Long productId, @PathVariable Long imageId) {
        return ApiResponse.ok(service.setPrimary(productId, imageId));
    }

    @DeleteMapping("/{imageId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long productId, @PathVariable Long imageId) {
        service.delete(productId, imageId);
    }
}