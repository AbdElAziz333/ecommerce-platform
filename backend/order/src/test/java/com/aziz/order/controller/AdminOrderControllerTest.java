package com.aziz.order.controller;

import com.aziz.order.controller.AdminOrderController;
import com.aziz.order.dto.response.OrderDto;
import com.aziz.order.dto.response.OrderSummaryDto;
import com.aziz.order.service.OrderService;
import com.aziz.order.util.enums.OrderStatus;
import com.aziz.order.util.enums.PaymentMethod;
import com.aziz.order.util.enums.PaymentStatus;
import com.aziz.order.util.exception.ApiException;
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
import java.util.UUID;

import static com.aziz.order.TestData.address;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(AdminOrderController.class)
class AdminOrderControllerTest {
    @Autowired
    MockMvc mvc;

    @MockitoBean
    OrderService service;

    static final UUID ID = UUID.randomUUID();

    static OrderDto dto(OrderStatus status) {
        return new OrderDto(ID, "ORD-1", status, PaymentStatus.PENDING, PaymentMethod.VISA, address(),
                BigDecimal.TEN, BigDecimal.ONE, new BigDecimal("11"), null, Instant.now(), List.of());
    }

    @Test
    void getOrders_withoutFilter_passesNullStatus() throws Exception {
        when(service.getAllOrders(null, 0)).thenReturn(List.of(
                new OrderSummaryDto(ID, "ORD-1", OrderStatus.PENDING, PaymentStatus.PENDING, BigDecimal.TEN, Instant.now())));

        mvc.perform(get("/api/v1/admin/orders"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].orderNumber").value("ORD-1"));
    }

    @Test
    void getOrders_withStatusAndPage() throws Exception {
        when(service.getAllOrders(OrderStatus.SHIPPED, 3)).thenReturn(List.of());

        mvc.perform(get("/api/v1/admin/orders").param("status", "SHIPPED").param("page", "3"))
                .andExpect(status().isOk());

        verify(service).getAllOrders(OrderStatus.SHIPPED, 3);
    }

    @Test
    void getOrders_unknownStatus_isBadRequest() throws Exception {
        mvc.perform(get("/api/v1/admin/orders").param("status", "NOPE")).andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void getOrders_negativePage_isBadRequest() throws Exception {
        mvc.perform(get("/api/v1/admin/orders").param("page", "-5")).andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void getOrder_returnsDto() throws Exception {
        when(service.getOrder(ID)).thenReturn(dto(OrderStatus.PENDING));

        mvc.perform(get("/api/v1/admin/orders/{id}", ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(ID.toString()));
    }

    @Test
    void getOrder_notFound() throws Exception {
        when(service.getOrder(ID)).thenThrow(ApiException.notFound("Order not found: " + ID));

        mvc.perform(get("/api/v1/admin/orders/{id}", ID)).andExpect(status().isNotFound());
    }

    @Test
    void updateStatus_valid() throws Exception {
        when(service.updateStatus(ID, OrderStatus.CONFIRMED)).thenReturn(dto(OrderStatus.CONFIRMED));

        mvc.perform(patch("/api/v1/admin/orders/{id}/status", ID)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"CONFIRMED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CONFIRMED"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"status\":null}", "{\"status\":\"BOGUS\"}", ""})
    void updateStatus_invalidBody_isBadRequest(String body) throws Exception {
        mvc.perform(patch("/api/v1/admin/orders/{id}/status", ID)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void updateStatus_invalidTransition_isBadRequest() throws Exception {
        when(service.updateStatus(any(), any())).thenThrow(ApiException.badRequest("Cannot change order status from PENDING to DELIVERED"));

        mvc.perform(patch("/api/v1/admin/orders/{id}/status", ID)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"DELIVERED\"}"))
                .andExpect(status().isBadRequest());
    }
}