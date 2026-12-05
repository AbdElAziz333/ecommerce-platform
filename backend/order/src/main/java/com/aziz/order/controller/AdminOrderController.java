package com.aziz.order.controller;

import com.aziz.order.dto.request.UpdateOrderStatusRequest;
import com.aziz.order.dto.response.OrderDto;
import com.aziz.order.dto.response.OrderSummaryDto;
import com.aziz.order.service.OrderService;
import com.aziz.order.util.ApiResponse;
import com.aziz.order.util.enums.OrderStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/orders")
@RequiredArgsConstructor
public class AdminOrderController {
    private final OrderService service;

    @GetMapping
    public ApiResponse<List<OrderSummaryDto>> getOrders(@RequestParam(required = false) OrderStatus status,
                                                        @RequestParam(defaultValue = "0") @Min(0) int page) {
        return ApiResponse.ok(service.getAllOrders(status, page));
    }

    @GetMapping("/{id}")
    public ApiResponse<OrderDto> getOrder(@PathVariable UUID id) {
        return ApiResponse.ok(service.getOrder(id));
    }

    @PatchMapping("/{id}/status")
    public ApiResponse<OrderDto> updateStatus(@PathVariable UUID id, @RequestBody @Valid UpdateOrderStatusRequest r) {
        return ApiResponse.ok(service.updateStatus(id, r.status()));
    }
}