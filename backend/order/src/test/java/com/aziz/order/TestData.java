package com.aziz.order;

import com.aziz.order.client.ProductClient;
import com.aziz.order.dto.request.CreateOrderRequest;
import com.aziz.order.dto.request.ShippingAddress;
import com.aziz.order.dto.response.VariantInfo;
import com.aziz.order.model.Order;
import com.aziz.order.model.OrderItem;
import com.aziz.order.util.enums.City;
import com.aziz.order.util.enums.PaymentMethod;
import feign.FeignException;
import feign.Request;
import feign.RequestTemplate;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;

public final class TestData {
    private TestData() {}

    public static final BigDecimal SHIPPING_FEE = new BigDecimal("50.00");

    public static ShippingAddress address() {
        return new ShippingAddress("1 Nile St", City.CAIRO, "Cairo", "11511");
    }

    public static VariantInfo variant(long id, String price, int stock) {
        return new VariantInfo(id, id * 10, "Product " + id, "product-" + id, "http://img/" + id,
                "SKU-" + id, new BigDecimal(price), stock, Map.of("color", "red"));
    }

    public static Order order(Long userId, VariantInfo... variants) {
        List<OrderItem> items = Arrays.stream(variants).map(v -> OrderItem.snapshot(v, 2)).toList();
        return Order.place(userId, address(), PaymentMethod.VISA, SHIPPING_FEE, "note", items);
    }

    public static CreateOrderRequest createOrderRequest() {
        return new CreateOrderRequest(address(), PaymentMethod.VISA, "leave at door");
    }

    public static void stubVariants(ProductClient client, VariantInfo... variants) {
        doAnswer(inv -> {
            Collection<Long> ids = inv.getArgument(0);
            return Arrays.stream(variants)
                    .filter(v -> ids.contains(v.variantId()))
                    .collect(Collectors.toMap(VariantInfo::variantId, Function.identity()));
        }).when(client).variantsById(any());
    }

    public static FeignException.Conflict feignConflict() {
        Request req = Request.create(Request.HttpMethod.POST, "/internal/variants/reserve",
                Map.of(), null, StandardCharsets.UTF_8, new RequestTemplate());
        return new FeignException.Conflict("conflict", req, null, Map.of());
    }
}