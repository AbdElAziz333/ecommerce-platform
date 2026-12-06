package com.aziz.order.service;

import com.aziz.order.client.ProductClient;
import com.aziz.order.dto.request.AddItemRequest;
import com.aziz.order.dto.request.CartOwner;
import com.aziz.order.dto.response.CartDto;
import com.aziz.order.dto.response.CartItemDto;
import com.aziz.order.model.Cart;
import com.aziz.order.repository.CartRepository;
import com.aziz.order.util.exception.ApiException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.Optional;

import static com.aziz.order.TestData.stubVariants;
import static com.aziz.order.TestData.variant;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CartServiceTest {

    static final CartOwner USER = new CartOwner(1L, null);
    static final CartOwner GUEST = new CartOwner(null, "guest-1");

    @Mock
    CartRepository repository;

    @Mock
    ProductClient productClient;

    @Mock
    TransactionTemplate tx;

    CartService service;

    @BeforeEach
    void setUp() {
        // run the transaction callback inline
        lenient().when(tx.execute(any())).thenAnswer(inv ->
                inv.<TransactionCallback<Object>>getArgument(0).doInTransaction(null));
        service = new CartService(repository, productClient, tx);
    }

    private static Cart userCart(Long userId, Object... variantIdAndQty) {
        Cart c = Cart.forUser(userId);

        for (int i = 0; i < variantIdAndQty.length; i += 2) {
            c.addItem(((Number) variantIdAndQty[i]).longValue(), (Integer) variantIdAndQty[i + 1]);
        }

        return c;
    }

    @Nested
    class Reads {
        @Test
        void getCart_returnsEmpty_whenUserHasNoCart() {
            when(repository.findByUserId(1L)).thenReturn(Optional.empty());

            assertThat(service.getCart(USER)).isSameAs(CartDto.EMPTY);
            verifyNoInteractions(productClient);
        }

        @Test
        void getCart_usesGuestLookup_forGuestOwner() {
            when(repository.findByGuestId("guest-1")).thenReturn(Optional.empty());

            service.getCart(GUEST);

            verify(repository).findByGuestId("guest-1");
            verify(repository, never()).findByUserId(any());
        }

        @Test
        void getCart_mapsItemsAndComputesTotals() {
            when(repository.findByUserId(1L)).thenReturn(Optional.of(userCart(1L, 10L, 2, 20L, 1)));
            stubVariants(productClient, variant(10, "100.00", 5), variant(20, "25.50", 5));

            CartDto dto = service.getCart(USER);

            assertThat(dto.items()).hasSize(2);
            assertThat(dto.itemCount()).isEqualTo(3);
            assertThat(dto.subtotal()).isEqualByComparingTo("225.50");
        }

        @Test
        void getCart_skipsItemsWhoseVariantNoLongerExists() {
            when(repository.findByUserId(1L)).thenReturn(Optional.of(userCart(1L, 10L, 2, 20L, 1)));
            stubVariants(productClient, variant(10, "100.00", 5));

            CartDto dto = service.getCart(USER);

            assertThat(dto.items()).extracting(CartItemDto::variantId).containsExactly(10L);
            assertThat(dto.itemCount()).isEqualTo(2);
        }

        @Test
        void getCart_flagsItemAsOutOfStock_whenStockBelowQuantity() {
            when(repository.findByUserId(1L)).thenReturn(Optional.of(userCart(1L, 10L, 3)));
            stubVariants(productClient, variant(10, "10.00", 2));

            CartItemDto item = service.getCart(USER).items().get(0);

            assertThat(item.inStock()).isFalse();
            assertThat(item.availableStock()).isEqualTo(2);
        }

        @Test
        void getItemCount_sumsQuantities() {
            when(repository.findByUserId(1L)).thenReturn(Optional.of(userCart(1L, 10L, 2, 20L, 4)));

            assertThat(service.getItemCount(USER)).isEqualTo(6);
        }

        @Test
        void getItemCount_isZero_whenNoCart() {
            when(repository.findByGuestId("guest-1")).thenReturn(Optional.empty());

            assertThat(service.getItemCount(GUEST)).isZero();
        }
    }

    @Nested
    class AddItem {
        @Test
        void throwsNotFound_whenVariantUnknown() {
            stubVariants(productClient);

            assertThatThrownBy(() -> service.addItem(USER, new AddItemRequest(10L, 1)))
                    .isInstanceOf(ApiException.class).hasMessageContaining("not found");
            verifyNoInteractions(repository);
        }

        @Test
        void throwsConflict_whenOutOfStock() {
            stubVariants(productClient, variant(10, "10.00", 0));

            assertThatThrownBy(() -> service.addItem(USER, new AddItemRequest(10L, 1)))
                    .isInstanceOf(ApiException.class).hasMessageContaining("out of stock");
            verifyNoInteractions(repository);
        }

        @Test
        void createsUserCart_whenNoneExists() {
            stubVariants(productClient, variant(10, "10.00", 5));
            when(repository.findByUserId(1L)).thenReturn(Optional.empty());
            when(repository.save(any(Cart.class))).thenAnswer(inv -> inv.getArgument(0));

            CartDto dto = service.addItem(USER, new AddItemRequest(10L, 2));

            verify(repository).save(argThat(c -> c.getUserId() != null && c.getUserId() == 1L && c.getGuestId() == null));
            assertThat(dto.itemCount()).isEqualTo(2);
            assertThat(dto.subtotal()).isEqualByComparingTo("20.00");
        }

        @Test
        void createsGuestCart_forGuestOwner() {
            stubVariants(productClient, variant(10, "10.00", 5));
            when(repository.findByGuestId("guest-1")).thenReturn(Optional.empty());
            when(repository.save(any(Cart.class))).thenAnswer(inv -> inv.getArgument(0));

            service.addItem(GUEST, new AddItemRequest(10L, 1));

            verify(repository).save(argThat(c -> "guest-1".equals(c.getGuestId()) && c.getUserId() == null));
        }

        @Test
        void incrementsExistingItem_andCapsAtMax() {
            Cart cart = userCart(1L, 10L, 98);
            stubVariants(productClient, variant(10, "10.00", 500));
            when(repository.findByUserId(1L)).thenReturn(Optional.of(cart));

            service.addItem(USER, new AddItemRequest(10L, 5));

            assertThat(cart.getItems()).singleElement().satisfies(i -> assertThat(i.getQuantity()).isEqualTo(Cart.MAX_QUANTITY));
            verify(repository, never()).save(any());
        }
    }

    @Nested
    class UpdateAndRemove {
        @Test
        void updateQuantity_setsNewQuantity() {
            Cart cart = userCart(1L, 10L, 2);
            when(repository.findByUserId(1L)).thenReturn(Optional.of(cart));
            stubVariants(productClient, variant(10, "10.00", 50));

            CartDto dto = service.updateQuantity(USER, 10L, 7);

            assertThat(dto.itemCount()).isEqualTo(7);
        }

        @Test
        void updateQuantity_toZero_removesItem() {
            Cart cart = userCart(1L, 10L, 2);
            when(repository.findByUserId(1L)).thenReturn(Optional.of(cart));

            CartDto dto = service.updateQuantity(USER, 10L, 0);

            assertThat(cart.getItems()).isEmpty();
            assertThat(dto).isSameAs(CartDto.EMPTY);
        }

        @Test
        void updateQuantity_throwsNotFound_whenCartMissing() {
            when(repository.findByUserId(1L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.updateQuantity(USER, 10L, 1))
                    .isInstanceOf(ApiException.class).hasMessageContaining("Cart not found");
        }

        @Test
        void updateQuantity_throwsNotFound_whenItemNotInCart() {
            when(repository.findByUserId(1L)).thenReturn(Optional.of(userCart(1L, 10L, 2)));

            assertThatThrownBy(() -> service.updateQuantity(USER, 99L, 1))
                    .isInstanceOf(ApiException.class).hasMessageContaining("Item not in cart");
        }

        @Test
        void removeItem_removesOnlyThatVariant() {
            Cart cart = userCart(1L, 10L, 2, 20L, 1);
            when(repository.findByUserId(1L)).thenReturn(Optional.of(cart));
            stubVariants(productClient, variant(20, "5.00", 5));

            CartDto dto = service.removeItem(USER, 10L);

            assertThat(dto.items()).extracting(CartItemDto::variantId).containsExactly(20L);
        }

        @Test
        void removeItem_throwsNotFound_whenCartMissing() {
            when(repository.findByGuestId("guest-1")).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.removeItem(GUEST, 10L)).isInstanceOf(ApiException.class);
        }
    }

    @Nested
    class MergeGuestCart {
        final CartOwner both = new CartOwner(1L, "guest-1");

        @Test
        void rejectsGuestOnlyOwner() {
            assertThatThrownBy(() -> service.mergeGuestCart(GUEST))
                    .isInstanceOf(ApiException.class).hasMessageContaining("Log in");
            verifyNoInteractions(repository);
        }

        @Test
        void withoutGuestId_justReturnsUserCart() {
            when(repository.findByUserId(1L)).thenReturn(Optional.empty());

            assertThat(service.mergeGuestCart(USER)).isSameAs(CartDto.EMPTY);
            verify(repository, never()).findByGuestId(any());
        }

        @Test
        void returnsEmpty_whenNeitherCartExists() {
            when(repository.findByGuestId("guest-1")).thenReturn(Optional.empty());
            when(repository.findByUserId(1L)).thenReturn(Optional.empty());

            assertThat(service.mergeGuestCart(both)).isSameAs(CartDto.EMPTY);
        }

        @Test
        void returnsUserCart_whenNoGuestCart() {
            Cart mine = userCart(1L, 10L, 2);
            when(repository.findByGuestId("guest-1")).thenReturn(Optional.empty());
            when(repository.findByUserId(1L)).thenReturn(Optional.of(mine));
            stubVariants(productClient, variant(10, "10.00", 5));

            assertThat(service.mergeGuestCart(both).itemCount()).isEqualTo(2);
            verify(repository, never()).delete(any());
        }

        @Test
        void guestCartIsClaimed_whenUserHasNoCart() {
            Cart guest = Cart.forGuest("guest-1");
            guest.addItem(10L, 3);
            when(repository.findByGuestId("guest-1")).thenReturn(Optional.of(guest));
            when(repository.findByUserId(1L)).thenReturn(Optional.empty());
            stubVariants(productClient, variant(10, "10.00", 5));

            CartDto dto = service.mergeGuestCart(both);

            assertThat(guest.getUserId()).isEqualTo(1L);
            assertThat(guest.getGuestId()).isNull();
            assertThat(dto.itemCount()).isEqualTo(3);
            verify(repository, never()).delete(any());
        }

        @Test
        void mergesQuantities_andDeletesGuestCart_whenBothExist() {
            Cart guest = Cart.forGuest("guest-1");
            guest.addItem(10L, 2);
            guest.addItem(20L, 1);
            Cart mine = userCart(1L, 10L, 1);
            when(repository.findByGuestId("guest-1")).thenReturn(Optional.of(guest));
            when(repository.findByUserId(1L)).thenReturn(Optional.of(mine));
            stubVariants(productClient, variant(10, "10.00", 50), variant(20, "5.00", 50));

            CartDto dto = service.mergeGuestCart(both);

            assertThat(dto.itemCount()).isEqualTo(4);
            assertThat(dto.subtotal()).isEqualByComparingTo(new BigDecimal("35.00"));
            verify(repository).delete(guest);
        }
    }
}