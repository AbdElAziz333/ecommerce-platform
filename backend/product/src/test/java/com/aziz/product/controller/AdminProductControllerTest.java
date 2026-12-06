package com.aziz.product.controller;

import com.aziz.product.dto.request.CreateProductRequest;
import com.aziz.product.dto.request.UpdateProductRequest;
import com.aziz.product.service.ProductService;
import com.aziz.product.util.exceptions.ApiException;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static com.aziz.product.TestData.createProductDto;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = AdminProductController.class, properties = "storage.type=none")
class AdminProductControllerTest {

    static final String URL = "/api/v1/admin/products";
    static final String VALID_CREATE = """
            {"name":"Blue T-Shirt","description":"Soft cotton","shortDescription":"Cotton tee",
             "variants":[{"sku":"TS-BLU-M","price":19.99,"stockQuantity":10,"optionValues":{"size":"M"}}]}
            """;
    static final String VALID_VARIANT = """
            {"sku":"TS-BLU-L","price":21.50,"stockQuantity":4,"optionValues":{"size":"L"}}
            """;

    @Autowired
    MockMvc mvc;

    @MockitoBean
    ProductService service;

    @Test
    void getById_wrapsDtoInEnvelope() throws Exception {
        when(service.getProductById(1L)).thenReturn(createProductDto());

        mvc.perform(get(URL + "/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.slug").value("blue-t-shirt-1a2b3c4d"))
                .andExpect(jsonPath("$.data.priceFrom").value(19.99))
                .andExpect(jsonPath("$.message").doesNotExist());
    }

    @Test
    void errorsUseTheErrorEnvelope() throws Exception {
        when(service.getProductById(9L)).thenThrow(ApiException.notFound("Product not found: 9"));
        when(service.getProductById(8L)).thenThrow(new IllegalStateException("secret internals"));

        mvc.perform(get(URL + "/9")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Product not found: 9"));
        mvc.perform(get(URL + "/8")).andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.message").value("Internal server error"));
        mvc.perform(get(URL + "/abc")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Invalid request"));
    }

    @Test
    void create_returns201AndForwardsRequest() throws Exception {
        when(service.createProduct(any())).thenReturn(createProductDto());

        mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(VALID_CREATE))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.id").value(1));

        ArgumentCaptor<CreateProductRequest> captor = ArgumentCaptor.forClass(CreateProductRequest.class);
        verify(service).createProduct(captor.capture());
        assertThat(captor.getValue().name()).isEqualTo("Blue T-Shirt");
        assertThat(captor.getValue().variants().get(0).price()).isEqualByComparingTo("19.99");
    }

    @Test
    void create_validatesBodyIncludingNestedVariants() throws Exception {
        mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\",\"description\":\"d\",\"shortDescription\":\"s\",\"variants\":[]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("name must not be blank")))
                .andExpect(jsonPath("$.message").value(containsString("variants")));

        mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(VALID_CREATE.replace("19.99", "-1")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("variants[0].price")));

        mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content("{not json"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void create_conflictsMapTo409() throws Exception {
        when(service.createProduct(any()))
                .thenThrow(ApiException.conflict("SKU already exists: X"))
                .thenThrow(new DataIntegrityViolationException("uk_sku"));

        mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(VALID_CREATE))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.message").value("SKU already exists: X"));
        mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(VALID_CREATE))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Request conflicts with current data, please retry"));
    }

    @Test
    void patch_acceptsPartialBodyButRejectsBlankValues() throws Exception {
        when(service.updateProduct(eq(1L), any())).thenReturn(createProductDto());

        mvc.perform(patch(URL + "/1").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"New\"}"))
                .andExpect(status().isOk());
        verify(service).updateProduct(1L, new UpdateProductRequest("New", null, null));

        mvc.perform(patch(URL + "/1").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"  \"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void delete_returns204() throws Exception {
        mvc.perform(delete(URL + "/1")).andExpect(status().isNoContent()).andExpect(content().string(""));
        verify(service).deleteProduct(1L);
    }

    @Test
    void addVariant_returns201AndValidates() throws Exception {
        when(service.addVariant(eq(1L), any())).thenReturn(createProductDto());

        mvc.perform(post(URL + "/1/variants").contentType(MediaType.APPLICATION_JSON).content(VALID_VARIANT))
                .andExpect(status().isCreated());
        mvc.perform(post(URL + "/1/variants").contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_VARIANT.replace("\"stockQuantity\":4", "\"stockQuantity\":-4")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("stockQuantity")));
    }

    @Test
    void updateVariant_isPartialAndRejectsBlankSku() throws Exception {
        when(service.updateVariant(eq(1L), eq(10L), any())).thenReturn(createProductDto());

        mvc.perform(patch(URL + "/1/variants/10").contentType(MediaType.APPLICATION_JSON).content("{\"price\":9.5}"))
                .andExpect(status().isOk());
        mvc.perform(patch(URL + "/1/variants/10").contentType(MediaType.APPLICATION_JSON).content("{\"sku\":\"\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void deleteVariant_returns204OrServiceError() throws Exception {
        mvc.perform(delete(URL + "/1/variants/10")).andExpect(status().isNoContent());
        verify(service).deleteVariant(1L, 10L);

        doThrow(ApiException.badRequest("A product must keep at least one variant"))
                .when(service).deleteVariant(1L, 11L);
        mvc.perform(delete(URL + "/1/variants/11")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("A product must keep at least one variant"));
    }
}