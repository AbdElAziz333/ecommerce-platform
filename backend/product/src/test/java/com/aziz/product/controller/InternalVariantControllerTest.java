package com.aziz.product.controller;

import com.aziz.product.dto.request.StockChange;
import com.aziz.product.dto.response.VariantInfo;
import com.aziz.product.service.InventoryService;
import com.aziz.product.util.exceptions.ApiException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = InternalVariantController.class, properties = "storage.type=none")
class InternalVariantControllerTest {

    static final String URL = "/internal/variants";

    @Autowired
    MockMvc mvc;

    @MockitoBean
    InventoryService service;

    @Test
    void find_returnsPlainListWithoutEnvelope() throws Exception {
        when(service.find(List.of(1L, 2L))).thenReturn(List.of(new VariantInfo(1L, 5L, "Shirt", "shirt-abc",
                "/media/a.png", "SKU-1", new BigDecimal("10.00"), 4, Map.of("size", "M"))));

        mvc.perform(get(URL).param("ids", "1,2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].variantId").value(1))
                .andExpect(jsonPath("$[0].imageUrl").value("/media/a.png"))
                .andExpect(jsonPath("$.success").doesNotExist());
    }

    @Test
    void find_requiresNumericIds() throws Exception {
        mvc.perform(get(URL)).andExpect(status().isBadRequest());
        mvc.perform(get(URL).param("ids", "a,b")).andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void reserveAndRelease_return204AndForwardChanges() throws Exception {
        String body = "[{\"variantId\":1,\"quantity\":2},{\"variantId\":3,\"quantity\":1}]";

        mvc.perform(post(URL + "/reserve").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isNoContent());
        mvc.perform(post(URL + "/release").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isNoContent());

        List<StockChange> expected = List.of(new StockChange(1L, 2), new StockChange(3L, 1));
        verify(service).reserve(expected);
        verify(service).release(expected);
    }

    @Test
    void reserve_insufficientStockIs409() throws Exception {
        doThrow(ApiException.conflict("Insufficient stock for variant 1")).when(service).reserve(any());

        mvc.perform(post(URL + "/reserve").contentType(MediaType.APPLICATION_JSON)
                        .content("[{\"variantId\":1,\"quantity\":2}]"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Insufficient stock for variant 1"));
    }

    @Test
    void reserveAndRelease_validateEveryElement() throws Exception {
        for (String path : List.of("/reserve", "/release")) {
            mvc.perform(post(URL + path).contentType(MediaType.APPLICATION_JSON)
                            .content("[{\"variantId\":1,\"quantity\":2},{\"variantId\":2,\"quantity\":0}]"))
                    .andExpect(status().isBadRequest());
            mvc.perform(post(URL + path).contentType(MediaType.APPLICATION_JSON).content("[{\"quantity\":2}]"))
                    .andExpect(status().isBadRequest());
        }
        verifyNoInteractions(service);
    }
}