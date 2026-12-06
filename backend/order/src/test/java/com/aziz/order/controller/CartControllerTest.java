package com.aziz.order.controller;

import com.aziz.order.dto.request.AddItemRequest;
import com.aziz.order.dto.request.CartOwner;
import com.aziz.order.dto.response.CartDto;
import com.aziz.order.dto.response.CartItemDto;
import com.aziz.order.service.CartService;
import com.aziz.order.util.exception.ApiException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static com.aziz.order.TestData.variant;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(CartController.class)
class CartControllerTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    ObjectMapper json;

    @MockitoBean
    CartService service;

    static final CartDto CART = CartDto.of(java.util.List.of(CartItemDto.of(variant(10, "10.00", 5), 2)));

    @Test
    void get_resolvesUserOwnerFromHeader() throws Exception {
        when(service.getCart(any())).thenReturn(CART);

        mvc.perform(get("/api/v1/cart").header("User-Id", "7"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.itemCount").value(2))
                .andExpect(jsonPath("$.data.items[0].variantId").value(10))
                .andExpect(jsonPath("$.data.subtotal").value(20.00));

        verify(service).getCart(new CartOwner(7L, null));
    }

    @Test
    void get_resolvesGuestOwnerFromSessionHeader() throws Exception {
        when(service.getCart(any())).thenReturn(CartDto.EMPTY);

        mvc.perform(get("/api/v1/cart").header("Session-Id", "abc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items").isEmpty());

        verify(service).getCart(new CartOwner(null, "abc"));
    }

    @Test
    void get_withBothHeaders_passesBoth() throws Exception {
        when(service.getCart(any())).thenReturn(CartDto.EMPTY);

        mvc.perform(get("/api/v1/cart").header("User-Id", "7").header("Session-Id", "abc"))
                .andExpect(status().isOk());

        verify(service).getCart(new CartOwner(7L, "abc"));
    }

    @Test
    void get_withoutIdentity_isBadRequest() throws Exception {
        mvc.perform(get("/api/v1/cart")).andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void get_withBlankSession_isBadRequest() throws Exception {
        mvc.perform(get("/api/v1/cart").header("Session-Id", " ")).andExpect(status().isBadRequest());
    }

    @Test
    void get_withNonNumericUserId_isBadRequest() throws Exception {
        mvc.perform(get("/api/v1/cart").header("User-Id", "abc")).andExpect(status().isBadRequest());
    }

    @Test
    void count_returnsNumber() throws Exception {
        when(service.getItemCount(any())).thenReturn(5);

        mvc.perform(get("/api/v1/cart/count").header("User-Id", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value(5));
    }

    @Test
    void add_validRequest_returnsCart() throws Exception {
        when(service.addItem(any(), any())).thenReturn(CART);

        mvc.perform(post("/api/v1/cart/items").header("User-Id", "1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(new AddItemRequest(10L, 2))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.itemCount").value(2));

        verify(service).addItem(new CartOwner(1L, null), new AddItemRequest(10L, 2));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{}",
            "{\"quantity\":1}",
            "{\"variantId\":10}",
            "{\"variantId\":10,\"quantity\":0}",
            "{\"variantId\":10,\"quantity\":100}",
            "{\"variantId\":10,\"quantity\":-3}",
            "not json"})
    void add_invalidBody_isBadRequest(String body) throws Exception {
        mvc.perform(post("/api/v1/cart/items").header("User-Id", "1")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void add_serviceConflict_isMappedToConflict() throws Exception {
        when(service.addItem(any(), any())).thenThrow(ApiException.conflict("Item is out of stock"));

        mvc.perform(post("/api/v1/cart/items").header("User-Id", "1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(new AddItemRequest(10L, 1))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void updateQuantity_valid() throws Exception {
        when(service.updateQuantity(any(), eq(10L), eq(5))).thenReturn(CART);

        mvc.perform(patch("/api/v1/cart/items/10").header("User-Id", "1")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"quantity\":5}"))
                .andExpect(status().isOk());

        verify(service).updateQuantity(new CartOwner(1L, null), 10L, 5);
    }

    @Test
    void updateQuantity_zeroIsAllowed() throws Exception {
        when(service.updateQuantity(any(), any(), anyInt())).thenReturn(CartDto.EMPTY);

        mvc.perform(patch("/api/v1/cart/items/10").header("User-Id", "1")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"quantity\":0}"))
                .andExpect(status().isOk());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"quantity\":-1}", "{\"quantity\":100}"})
    void updateQuantity_invalid_isBadRequest(String body) throws Exception {
        mvc.perform(patch("/api/v1/cart/items/10").header("User-Id", "1")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void updateQuantity_nonNumericVariantId_isBadRequest() throws Exception {
        mvc.perform(patch("/api/v1/cart/items/abc").header("User-Id", "1")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"quantity\":1}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void updateQuantity_cartMissing_isNotFound() throws Exception {
        when(service.updateQuantity(any(), any(), anyInt())).thenThrow(ApiException.notFound("Cart not found"));

        mvc.perform(patch("/api/v1/cart/items/10").header("User-Id", "1")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"quantity\":1}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void remove_delegatesToService() throws Exception {
        when(service.removeItem(any(), eq(10L))).thenReturn(CartDto.EMPTY);

        mvc.perform(delete("/api/v1/cart/items/10").header("Session-Id", "abc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.itemCount").value(0));

        verify(service).removeItem(new CartOwner(null, "abc"), 10L);
    }

    @Test
    void merge_delegatesToService() throws Exception {
        when(service.mergeGuestCart(any())).thenReturn(CART);

        mvc.perform(post("/api/v1/cart/merge").header("User-Id", "1").header("Session-Id", "abc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.itemCount").value(2));

        verify(service).mergeGuestCart(new CartOwner(1L, "abc"));
    }

    @Test
    void merge_asGuest_isUnauthorized() throws Exception {
        when(service.mergeGuestCart(any())).thenThrow(ApiException.unauthorized("Log in to merge your cart"));

        mvc.perform(post("/api/v1/cart/merge").header("Session-Id", "abc"))
                .andExpect(status().isUnauthorized());
    }
}