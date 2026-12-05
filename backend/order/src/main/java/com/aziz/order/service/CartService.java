package com.aziz.order.service;

import com.aziz.order.client.ProductClient;
import com.aziz.order.dto.request.AddItemRequest;
import com.aziz.order.dto.request.CartOwner;
import com.aziz.order.dto.response.CartDto;
import com.aziz.order.dto.response.CartItemDto;
import com.aziz.order.dto.response.VariantInfo;
import com.aziz.order.model.Cart;
import com.aziz.order.model.CartItem;
import com.aziz.order.repository.CartRepository;
import com.aziz.order.util.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Supplier;

@Service
@RequiredArgsConstructor
public class CartService {
    private final CartRepository repository;
    private final ProductClient productClient;
    private final TransactionTemplate tx;

    // Reads need no transaction: the repository loads items eagerly, and remote calls stay outside any DB transaction.
    public CartDto getCart(CartOwner owner) {
        return find(owner).map(this::toDto).orElse(CartDto.EMPTY);
    }

    public int getItemCount(CartOwner owner) {
        return find(owner).map(Cart::itemCount).orElse(0);
    }

    public CartDto addItem(CartOwner owner, AddItemRequest r) {
        VariantInfo variant = productClient.variantsById(List.of(r.variantId())).get(r.variantId());

        if (variant == null) {
            throw ApiException.notFound("Product variant not found");
        }

        if (variant.stockQuantity() < 1) {
            throw ApiException.conflict("Item is out of stock");
        }

        return modify(() -> find(owner).orElseGet(() -> repository.save(newCart(owner))),
                cart -> cart.addItem(r.variantId(), r.quantity()));
    }

    public CartDto updateQuantity(CartOwner owner, Long variantId, int quantity) {
        return modify(() -> require(owner), cart -> cart.setQuantity(variantId, quantity));
    }

    public CartDto removeItem(CartOwner owner, Long variantId) {
        return modify(() -> require(owner), cart -> cart.removeItem(variantId));
    }

    public CartDto mergeGuestCart(CartOwner owner) {
        if (!owner.isUser()) {
            throw ApiException.unauthorized("Log in to merge your cart");
        }

        if (owner.guestId() == null) {
            return getCart(owner);
        }

        Cart merged = tx.execute(status -> {
            Cart guest = repository.findByGuestId(owner.guestId()).orElse(null);
            Cart mine = repository.findByUserId(owner.userId()).orElse(null);

            if (guest == null) {
                return mine;
            }

            if (mine == null) {
                guest.claimFor(owner.userId());
                return guest;
            }

            mine.mergeFrom(guest);
            repository.delete(guest);
            return mine;
        });

        return merged == null ? CartDto.EMPTY : toDto(merged);
    }

    private CartDto modify(Supplier<Cart> cart, Consumer<Cart> change) {
        return toDto(tx.execute(status -> {
            Cart c = cart.get();
            change.accept(c);
            return c;
        }));
    }

    private Optional<Cart> find(CartOwner o) {
        return o.isUser() ? repository.findByUserId(o.userId()) : repository.findByGuestId(o.guestId());
    }

    private Cart require(CartOwner o) {
        return find(o).orElseThrow(() -> ApiException.notFound("Cart not found"));
    }

    private Cart newCart(CartOwner o) {
        return o.isUser() ? Cart.forUser(o.userId()) : Cart.forGuest(o.guestId());
    }

    private CartDto toDto(Cart cart) {
        Map<Long, VariantInfo> variants = productClient.variantsById(
                cart.getItems().stream().map(CartItem::getVariantId).toList());

        return CartDto.of(cart.getItems().stream()
                .filter(i -> variants.containsKey(i.getVariantId()))
                .map(i -> CartItemDto.of(variants.get(i.getVariantId()), i.getQuantity()))
                .toList());
    }
}