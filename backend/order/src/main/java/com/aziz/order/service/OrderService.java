package com.aziz.order.service;

import com.aziz.order.client.ProductClient;
import com.aziz.order.dto.response.*;
import com.aziz.order.model.Cart;
import com.aziz.order.model.CartItem;
import com.aziz.order.model.OrderItem;
import com.aziz.order.dto.request.CreateOrderRequest;
import com.aziz.order.model.Order;
import com.aziz.order.repository.CartRepository;
import com.aziz.order.repository.OrderRepository;
import com.aziz.order.util.enums.OrderStatus;
import com.aziz.order.util.exception.*;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderService {
    private static final int PAGE_SIZE = 20;

    private final OrderRepository repository;
    private final CartRepository carts;
    private final ProductClient productClient;
    private final OrderProperties properties;
    private final TransactionTemplate tx;

    public List<OrderSummaryDto> getMyOrders(Long userId, int page) {
        return repository.findByUserId(userId, pageable(page)).map(OrderSummaryDto::from).toList();
    }

    public List<OrderSummaryDto> getAllOrders(OrderStatus status, int page) {
        Page<Order> orders = status == null
                ? repository.findAll(pageable(page))
                : repository.findByStatus(status, pageable(page));
        return orders.map(OrderSummaryDto::from).toList();
    }

    public OrderDto getMyOrder(Long userId, UUID id) {
        return OrderDto.from(repository.findByIdAndUserId(id, userId).orElseThrow(() -> notFound(id)));
    }

    public OrderDto getOrder(UUID id) {
        return OrderDto.from(repository.findById(id).orElseThrow(() -> notFound(id)));
    }

    public OrderDto createOrder(Long userId, CreateOrderRequest request) {
        List<StockChange> reserved = new ArrayList<>();   // filled once stock is reserved, so a later failure can undo it

        try {
            Order order = tx.execute(status -> place(userId, request, reserved));
            log.info("Order {} created for user {}", order.getOrderNumber(), userId);
            return OrderDto.from(order);
        } catch (RuntimeException e) {
            if (!reserved.isEmpty()) {
                release(reserved);
            }

            throw e;
        }
    }

    public OrderDto cancelOrder(Long userId, UUID id) {
        return changeStatus(() -> repository.findByIdAndUserId(id, userId).orElseThrow(() -> notFound(id)),
                OrderStatus.CANCELLED);
    }

    public OrderDto updateStatus(UUID id, OrderStatus next) {
        return changeStatus(() -> repository.findById(id).orElseThrow(() -> notFound(id)), next);
    }

    private Order place(Long userId, CreateOrderRequest request, List<StockChange> reserved) {
        Cart cart = carts.findForUpdateByUserId(userId)
                .filter(c -> !c.getItems().isEmpty())
                .orElseThrow(() -> ApiException.badRequest("Your cart is empty"));

        Map<Long, VariantInfo> variants = productClient.variantsById(
                cart.getItems().stream().map(CartItem::getVariantId).toList());

        List<OrderItem> items = cart.getItems().stream().map(ci -> {
            VariantInfo v = variants.get(ci.getVariantId());

            if (v == null) {
                throw ApiException.badRequest("Some items in your cart are no longer available");
            }

            return OrderItem.snapshot(v, ci.getQuantity());
        }).toList();

        List<StockChange> changes = stockChanges(items);
        reserve(changes);
        reserved.addAll(changes);

        Order order = repository.save(Order.place(userId, request.shippingAddress(), request.paymentMethod(),
                properties.shippingFee(), request.notes(), items));

        cart.clear();
        return order;
    }

    private OrderDto changeStatus(Supplier<Order> lookup, OrderStatus next) {
        Order order = tx.execute(status -> {
            Order o = lookup.get();
            o.changeStatus(next);   // validates the transition; @Version makes concurrent changes fail
            return o;
        });

        // reached exactly once per order, thanks to the transition rules
        if (next == OrderStatus.CANCELLED) {
            release(stockChanges(order.getItems()));
        }

        log.info("Order {} is now {}", order.getOrderNumber(), order.getStatus());
        return OrderDto.from(order);
    }

    private void reserve(List<StockChange> changes) {
        try {
            productClient.reserve(changes);
        } catch (FeignException.Conflict e) {
            throw ApiException.conflict("Some items are out of stock");
        }
    }

    private void release(List<StockChange> changes) {
        try {
            productClient.release(changes);
        } catch (RuntimeException e) {
            log.error("Failed to release stock {}. Manual reconciliation needed", changes, e);
        }
    }

    private static List<StockChange> stockChanges(List<OrderItem> items) {
        return items.stream().map(i -> new StockChange(i.getVariantId(), i.getQuantity())).toList();
    }

    private static Pageable pageable(int page) {
        return PageRequest.of(page, PAGE_SIZE, Sort.by(Sort.Direction.DESC, "createdAt"));
    }

    private static ApiException notFound(UUID id) {
        return ApiException.notFound("Order not found: " + id);
    }
}