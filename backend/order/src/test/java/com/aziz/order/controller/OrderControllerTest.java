package com.aziz.order.controller;

import com.aziz.order.dto.request.CreateOrderRequest;
import com.aziz.order.dto.response.OrderDto;
import com.aziz.order.dto.response.OrderItemDto;
import com.aziz.order.dto.response.OrderSummaryDto;
import com.aziz.order.service.OrderService;
import com.aziz.order.util.enums.OrderStatus;
import com.aziz.order.util.enums.PaymentMethod;
import com.aziz.order.util.enums.PaymentStatus;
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

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.aziz.order.TestData.address;
import static com.aziz.order.TestData.createOrderRequest;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(OrderController.class)
class OrderControllerTest {
    @Autowired
    MockMvc mvc;

    @Autowired
    ObjectMapper json;

    @MockitoBean
    OrderService service;

    static final UUID ID = UUID.randomUUID();

    static OrderDto orderDto() {
        return new OrderDto(ID, "ORD-123", OrderStatus.PENDING, PaymentStatus.PENDING, PaymentMethod.VISA, address(),
                new BigDecimal("20.00"), new BigDecimal("50.00"), new BigDecimal("70.00"), "note", Instant.now(),
                List.of(new OrderItemDto(10L, 100L, "Product 10", "SKU-10", Map.of("color", "red"), 2,
                        new BigDecimal("10.00"), new BigDecimal("20.00"))));
    }

    @Test
    void getOrders_defaultsToPageZero() throws Exception {
        when(service.getMyOrders(1L, 0)).thenReturn(List.of(
                new OrderSummaryDto(ID, "ORD-123", OrderStatus.PENDING, PaymentStatus.PENDING, new BigDecimal("70.00"), Instant.now())));

        mvc.perform(get("/api/v1/orders").header("User-Id", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].orderNumber").value("ORD-123"))
                .andExpect(jsonPath("$.data[0].totalAmount").value(70.00));
    }

    @Test
    void getOrders_passesPage() throws Exception {
        when(service.getMyOrders(1L, 2)).thenReturn(List.of());

        mvc.perform(get("/api/v1/orders").header("User-Id", "1").param("page", "2")).andExpect(status().isOk());

        verify(service).getMyOrders(1L, 2);
    }

    @Test
    void getOrders_negativePage_isBadRequest() throws Exception {
        mvc.perform(get("/api/v1/orders").header("User-Id", "1").param("page", "-1"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void getOrders_missingUserHeader_isBadRequest() throws Exception {
        mvc.perform(get("/api/v1/orders")).andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void getOrder_returnsFullDto() throws Exception {
        when(service.getMyOrder(1L, ID)).thenReturn(orderDto());

        mvc.perform(get("/api/v1/orders/{id}", ID).header("User-Id", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(ID.toString()))
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.shippingAddress.city").value("CAIRO"))
                .andExpect(jsonPath("$.data.items[0].sku").value("SKU-10"));
    }

    @Test
    void getOrder_invalidUuid_isBadRequest() throws Exception {
        mvc.perform(get("/api/v1/orders/not-a-uuid").header("User-Id", "1")).andExpect(status().isBadRequest());
    }

    @Test
    void getOrder_notFound() throws Exception {
        when(service.getMyOrder(1L, ID)).thenThrow(ApiException.notFound("Order not found: " + ID));

        mvc.perform(get("/api/v1/orders/{id}", ID).header("User-Id", "1"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void createOrder_returns201() throws Exception {
        when(service.createOrder(any(), any())).thenReturn(orderDto());

        mvc.perform(post("/api/v1/orders").header("User-Id", "1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(createOrderRequest())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.orderNumber").value("ORD-123"));

        verify(service).createOrder(1L, createOrderRequest());
    }

    @Test
    void createOrder_notesAreOptional() throws Exception {
        when(service.createOrder(any(), any())).thenReturn(orderDto());

        mvc.perform(post("/api/v1/orders").header("User-Id", "1").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"shippingAddress":{"streetLine":"1 Nile St","city":"CAIRO","state":"Cairo","postalCode":"11511"},
                                 "paymentMethod":"VODAFONE_CASH"}"""))
                .andExpect(status().isCreated());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{}",
            // missing payment method
            "{\"shippingAddress\":{\"streetLine\":\"x\",\"city\":\"CAIRO\",\"state\":\"s\",\"postalCode\":\"1\"}}",
            // missing address
            "{\"paymentMethod\":\"VISA\"}",
            // blank street
            "{\"shippingAddress\":{\"streetLine\":\" \",\"city\":\"CAIRO\",\"state\":\"s\",\"postalCode\":\"1\"},\"paymentMethod\":\"VISA\"}",
            // missing city
            "{\"shippingAddress\":{\"streetLine\":\"x\",\"state\":\"s\",\"postalCode\":\"1\"},\"paymentMethod\":\"VISA\"}",
            // unknown city
            "{\"shippingAddress\":{\"streetLine\":\"x\",\"city\":\"LONDON\",\"state\":\"s\",\"postalCode\":\"1\"},\"paymentMethod\":\"VISA\"}",
            // unknown payment method
            "{\"shippingAddress\":{\"streetLine\":\"x\",\"city\":\"CAIRO\",\"state\":\"s\",\"postalCode\":\"1\"},\"paymentMethod\":\"BITCOIN\"}",
            // postal code too long
            "{\"shippingAddress\":{\"streetLine\":\"x\",\"city\":\"CAIRO\",\"state\":\"s\",\"postalCode\":\"123456789012345678901\"},\"paymentMethod\":\"VISA\"}"})
    void createOrder_invalidBody_isBadRequest(String body) throws Exception {
        mvc.perform(post("/api/v1/orders").header("User-Id", "1")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void createOrder_notesLongerThan1000_isBadRequest() throws Exception {
        CreateOrderRequest r = new CreateOrderRequest(address(), PaymentMethod.VISA, "x".repeat(1001));

        mvc.perform(post("/api/v1/orders").header("User-Id", "1")
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(r)))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void createOrder_emptyCart_isBadRequest() throws Exception {
        when(service.createOrder(any(), any())).thenThrow(ApiException.badRequest("Your cart is empty"));

        mvc.perform(post("/api/v1/orders").header("User-Id", "1")
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(createOrderRequest())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Your cart is empty"));
    }

    @Test
    void createOrder_outOfStock_isConflict() throws Exception {
        when(service.createOrder(any(), any())).thenThrow(ApiException.conflict("Some items are out of stock"));

        mvc.perform(post("/api/v1/orders").header("User-Id", "1")
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(createOrderRequest())))
                .andExpect(status().isConflict());
    }

    @Test
    void createOrder_missingUserHeader_isBadRequest() throws Exception {
        mvc.perform(post("/api/v1/orders").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(createOrderRequest())))
                .andExpect(status().isBadRequest());
    }

    @Test
    void cancelOrder_delegatesToService() throws Exception {
        when(service.cancelOrder(1L, ID)).thenReturn(orderDto());

        mvc.perform(post("/api/v1/orders/{id}/cancel", ID).header("User-Id", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        verify(service).cancelOrder(1L, ID);
    }

    @Test
    void cancelOrder_invalidTransition_isBadRequest() throws Exception {
        when(service.cancelOrder(1L, ID)).thenThrow(ApiException.badRequest("Cannot change order status from SHIPPED to CANCELLED"));

        mvc.perform(post("/api/v1/orders/{id}/cancel", ID).header("User-Id", "1"))
                .andExpect(status().isBadRequest());
    }
}