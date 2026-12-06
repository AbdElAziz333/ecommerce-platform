package com.aziz.product.controller;

import com.aziz.product.service.ProductService;
import com.aziz.product.util.exceptions.ApiException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static com.aziz.product.TestData.createProductDto;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = ProductController.class, properties = "storage.type=none")
class ProductControllerTest {

    @Autowired
    MockMvc mvc;

    @MockitoBean
    ProductService service;

    @Test
    void list_defaultsToPageZeroAndPassesPage() throws Exception {
        when(service.getProducts(0)).thenReturn(List.of(createProductDto()));
        when(service.getProducts(3)).thenReturn(List.of());

        mvc.perform(get("/api/v1/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].name").value("Blue T-Shirt"));
        mvc.perform(get("/api/v1/products").param("page", "3"))
                .andExpect(jsonPath("$.data").isEmpty());
    }

    @Test
    void list_rejectsNegativeOrNonNumericPage() throws Exception {
        mvc.perform(get("/api/v1/products").param("page", "-1")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/products").param("page", "abc")).andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void bySlug_foundAndNotFound() throws Exception {
        when(service.getProductBySlug("blue")).thenReturn(createProductDto());
        when(service.getProductBySlug("nope")).thenThrow(ApiException.notFound("Product not found: nope"));

        mvc.perform(get("/api/v1/products/blue")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.slug").value("blue-t-shirt-1a2b3c4d"));
        mvc.perform(get("/api/v1/products/nope")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Product not found: nope"));
    }
}