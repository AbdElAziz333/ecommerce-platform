package com.aziz.order.service;

import com.aziz.order.client.ProductClient;
import com.aziz.order.dto.response.*;
import com.aziz.order.model.Cart;
import com.aziz.order.model.Order;
import com.aziz.order.repository.CartRepository;
import com.aziz.order.repository.OrderRepository;
import com.aziz.order.util.enums.OrderStatus;
import com.aziz.order.util.enums.PaymentStatus;
import com.aziz.order.util.exception.ApiException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static com.aziz.order.TestData.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    static final Long USER_ID = 1L;

    @Mock
    OrderRepository repository;

    @Mock
    CartRepository carts;

    @Mock
    ProductClient productClient;

    @Mock
    TransactionTemplate tx;

    @Captor
    ArgumentCaptor<Pageable> pageable;

    @Captor
    ArgumentCaptor<List<StockChange>> changes;

    OrderService service;

    @BeforeEach
    void setUp() {
        lenient().when(tx.execute(any())).thenAnswer(inv ->
                inv.<TransactionCallback<Object>>getArgument(0).doInTransaction(null));
        service = new OrderService(repository, carts, productClient, new OrderProperties(SHIPPING_FEE), tx);
    }

    private Cart cartWith(Object... variantIdAndQty) {
        Cart c = Cart.forUser(USER_ID);

        for (int i = 0; i < variantIdAndQty.length; i += 2) {
            c.addItem(((Number) variantIdAndQty[i]).longValue(), (Integer) variantIdAndQty[i + 1]);
        }

        return c;
    }

    @Nested
    class Queries {
        @Test
        void getMyOrders_usesPageSize20_sortedByCreatedAtDesc() {
            Order order = order(USER_ID, variant(10, "10.00", 5));
            when(repository.findByUserId(eq(USER_ID), any(Pageable.class))).thenReturn(new PageImpl<>(List.of(order)));

            List<OrderSummaryDto> result = service.getMyOrders(USER_ID, 3);

            verify(repository).findByUserId(eq(USER_ID), pageable.capture());
            assertThat(pageable.getValue().getPageNumber()).isEqualTo(3);
            assertThat(pageable.getValue().getPageSize()).isEqualTo(20);
            assertThat(pageable.getValue().getSort().getOrderFor("createdAt").getDirection()).isEqualTo(Sort.Direction.DESC);
            assertThat(result).singleElement().satisfies(s -> {
                assertThat(s.orderNumber()).isEqualTo(order.getOrderNumber());
                assertThat(s.totalAmount()).isEqualByComparingTo("70.00");
            });
        }

        @Test
        void getAllOrders_withoutStatus_usesFindAll() {
            when(repository.findAll(any(Pageable.class))).thenReturn(new PageImpl<>(List.of()));

            assertThat(service.getAllOrders(null, 0)).isEmpty();

            verify(repository).findAll(any(Pageable.class));
            verify(repository, never()).findByStatus(any(), any());
        }

        @Test
        void getAllOrders_withStatus_filtersByStatus() {
            when(repository.findByStatus(eq(OrderStatus.SHIPPED), any(Pageable.class))).thenReturn(new PageImpl<>(List.of()));

            service.getAllOrders(OrderStatus.SHIPPED, 0);

            verify(repository).findByStatus(eq(OrderStatus.SHIPPED), any(Pageable.class));
            verify(repository, never()).findAll(any(Pageable.class));
        }

        @Test
        void getMyOrder_returnsDtoWithItems() {
            UUID id = UUID.randomUUID();
            when(repository.findByIdAndUserId(id, USER_ID)).thenReturn(Optional.of(order(USER_ID, variant(10, "10.00", 5))));

            OrderDto dto = service.getMyOrder(USER_ID, id);

            assertThat(dto.items()).hasSize(1);
            assertThat(dto.totalAmount()).isEqualByComparingTo("70.00");
        }

        @Test
        void getMyOrder_throwsNotFound_forOtherUsersOrder() {
            UUID id = UUID.randomUUID();
            when(repository.findByIdAndUserId(id, USER_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.getMyOrder(USER_ID, id))
                    .isInstanceOf(ApiException.class).hasMessageContaining(id.toString());
        }

        @Test
        void getOrder_returnsDto() {
            UUID id = UUID.randomUUID();
            when(repository.findById(id)).thenReturn(Optional.of(order(USER_ID, variant(10, "10.00", 5))));

            assertThat(service.getOrder(id).status()).isEqualTo(OrderStatus.PENDING);
        }

        @Test
        void getOrder_throwsNotFound() {
            UUID id = UUID.randomUUID();
            when(repository.findById(id)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.getOrder(id)).isInstanceOf(ApiException.class);
        }
    }

    @Nested
    class CreateOrder {
        @Test
        void success_reservesStock_savesOrder_andClearsCart() {
            Cart cart = cartWith(10L, 2, 20L, 1);
            when(carts.findForUpdateByUserId(USER_ID)).thenReturn(Optional.of(cart));
            stubVariants(productClient, variant(10, "100.00", 5), variant(20, "25.50", 5));
            when(repository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

            OrderDto dto = service.createOrder(USER_ID, createOrderRequest());

            verify(productClient).reserve(changes.capture());
            assertThat(changes.getValue()).containsExactlyInAnyOrder(new StockChange(10L, 2), new StockChange(20L, 1));
            assertThat(dto.status()).isEqualTo(OrderStatus.PENDING);
            assertThat(dto.paymentStatus()).isEqualTo(PaymentStatus.PENDING);
            assertThat(dto.subtotal()).isEqualByComparingTo("225.50");
            assertThat(dto.shippingAmount()).isEqualByComparingTo("50.00");
            assertThat(dto.totalAmount()).isEqualByComparingTo("275.50");
            assertThat(dto.items()).hasSize(2);
            assertThat(dto.orderNumber()).startsWith("ORD-");
            assertThat(cart.getItems()).isEmpty();
            verify(productClient, never()).release(any());
        }

        @Test
        void snapshotsVariantPriceAndName() {
            when(carts.findForUpdateByUserId(USER_ID)).thenReturn(Optional.of(cartWith(10L, 1)));
            stubVariants(productClient, variant(10, "99.99", 5));
            when(repository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

            OrderItemDto item = service.createOrder(USER_ID, createOrderRequest()).items().get(0);

            assertThat(item.unitPrice()).isEqualByComparingTo("99.99");
            assertThat(item.productName()).isEqualTo("Product 10");
            assertThat(item.sku()).isEqualTo("SKU-10");
        }

        @Test
        void missingCart_isBadRequest() {
            when(carts.findForUpdateByUserId(USER_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.createOrder(USER_ID, createOrderRequest()))
                    .isInstanceOf(ApiException.class).hasMessageContaining("cart is empty");
            verifyNoInteractions(productClient);
            verify(repository, never()).save(any());
        }

        @Test
        void emptyCart_isBadRequest() {
            when(carts.findForUpdateByUserId(USER_ID)).thenReturn(Optional.of(Cart.forUser(USER_ID)));

            assertThatThrownBy(() -> service.createOrder(USER_ID, createOrderRequest()))
                    .isInstanceOf(ApiException.class).hasMessageContaining("cart is empty");
            verify(productClient, never()).reserve(any());
        }

        @Test
        void unavailableVariant_isBadRequest_andNothingReservedOrReleased() {
            when(carts.findForUpdateByUserId(USER_ID)).thenReturn(Optional.of(cartWith(10L, 1, 20L, 1)));
            stubVariants(productClient, variant(10, "10.00", 5));

            assertThatThrownBy(() -> service.createOrder(USER_ID, createOrderRequest()))
                    .isInstanceOf(ApiException.class).hasMessageContaining("no longer available");
            verify(productClient, never()).reserve(any());
            verify(productClient, never()).release(any());
        }

        @Test
        void reserveConflict_becomesApiConflict_withoutRelease() {
            Cart cart = cartWith(10L, 1);
            when(carts.findForUpdateByUserId(USER_ID)).thenReturn(Optional.of(cart));
            stubVariants(productClient, variant(10, "10.00", 5));
            doThrow(feignConflict()).when(productClient).reserve(any());

            assertThatThrownBy(() -> service.createOrder(USER_ID, createOrderRequest()))
                    .isInstanceOf(ApiException.class).hasMessageContaining("out of stock");
            verify(productClient, never()).release(any());
            verify(repository, never()).save(any());
            assertThat(cart.getItems()).hasSize(1);
        }

        @Test
        void failureAfterReserve_releasesReservedStock_andRethrows() {
            when(carts.findForUpdateByUserId(USER_ID)).thenReturn(Optional.of(cartWith(10L, 2)));
            stubVariants(productClient, variant(10, "10.00", 5));
            when(repository.save(any(Order.class))).thenThrow(new IllegalStateException("db down"));

            assertThatThrownBy(() -> service.createOrder(USER_ID, createOrderRequest()))
                    .isInstanceOf(IllegalStateException.class).hasMessage("db down");

            verify(productClient).release(changes.capture());
            assertThat(changes.getValue()).containsExactly(new StockChange(10L, 2));
        }

        @Test
        void failedRelease_doesNotMaskOriginalException() {
            when(carts.findForUpdateByUserId(USER_ID)).thenReturn(Optional.of(cartWith(10L, 2)));
            stubVariants(productClient, variant(10, "10.00", 5));
            when(repository.save(any(Order.class))).thenThrow(new IllegalStateException("db down"));
            doThrow(new RuntimeException("product down")).when(productClient).release(any());

            assertThatThrownBy(() -> service.createOrder(USER_ID, createOrderRequest()))
                    .isInstanceOf(IllegalStateException.class).hasMessage("db down");
        }
    }

    @Nested
    class StatusChanges {
        @Test
        void cancelOrder_cancels_andReleasesStock() {
            UUID id = UUID.randomUUID();
            Order order = order(USER_ID, variant(10, "10.00", 5), variant(20, "5.00", 5));
            when(repository.findByIdAndUserId(id, USER_ID)).thenReturn(Optional.of(order));

            OrderDto dto = service.cancelOrder(USER_ID, id);

            assertThat(dto.status()).isEqualTo(OrderStatus.CANCELLED);
            verify(productClient).release(changes.capture());
            assertThat(changes.getValue()).containsExactlyInAnyOrder(new StockChange(10L, 2), new StockChange(20L, 2));
        }

        @Test
        void cancelOrder_notFound_forOtherUser() {
            UUID id = UUID.randomUUID();
            when(repository.findByIdAndUserId(id, USER_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.cancelOrder(USER_ID, id)).isInstanceOf(ApiException.class);
            verifyNoInteractions(productClient);
        }

        @Test
        void cancelOrder_afterShipping_isRejected_andDoesNotRelease() {
            UUID id = UUID.randomUUID();
            Order order = order(USER_ID, variant(10, "10.00", 5));
            order.changeStatus(OrderStatus.CONFIRMED);
            order.changeStatus(OrderStatus.SHIPPED);
            when(repository.findByIdAndUserId(id, USER_ID)).thenReturn(Optional.of(order));

            assertThatThrownBy(() -> service.cancelOrder(USER_ID, id))
                    .isInstanceOf(ApiException.class).hasMessageContaining("SHIPPED");
            verify(productClient, never()).release(any());
        }

        @Test
        void updateStatus_toConfirmed_doesNotRelease() {
            UUID id = UUID.randomUUID();
            when(repository.findById(id)).thenReturn(Optional.of(order(USER_ID, variant(10, "10.00", 5))));

            assertThat(service.updateStatus(id, OrderStatus.CONFIRMED).status()).isEqualTo(OrderStatus.CONFIRMED);
            verify(productClient, never()).release(any());
        }

        @Test
        void updateStatus_toCancelled_releasesStock() {
            UUID id = UUID.randomUUID();
            when(repository.findById(id)).thenReturn(Optional.of(order(USER_ID, variant(10, "10.00", 5))));

            service.updateStatus(id, OrderStatus.CANCELLED);

            verify(productClient).release(List.of(new StockChange(10L, 2)));
        }

        @Test
        void updateStatus_invalidTransition_isBadRequest() {
            UUID id = UUID.randomUUID();
            when(repository.findById(id)).thenReturn(Optional.of(order(USER_ID, variant(10, "10.00", 5))));

            assertThatThrownBy(() -> service.updateStatus(id, OrderStatus.DELIVERED))
                    .isInstanceOf(ApiException.class).hasMessageContaining("PENDING").hasMessageContaining("DELIVERED");
        }

        @Test
        void updateStatus_notFound() {
            UUID id = UUID.randomUUID();
            when(repository.findById(id)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.updateStatus(id, OrderStatus.CONFIRMED)).isInstanceOf(ApiException.class);
        }

        @Test
        void cancel_succeeds_evenWhenReleaseCallFails() {
            UUID id = UUID.randomUUID();
            when(repository.findById(id)).thenReturn(Optional.of(order(USER_ID, variant(10, "10.00", 5))));
            doThrow(new RuntimeException("product down")).when(productClient).release(any());

            assertThat(service.updateStatus(id, OrderStatus.CANCELLED).status()).isEqualTo(OrderStatus.CANCELLED);
        }
    }
}