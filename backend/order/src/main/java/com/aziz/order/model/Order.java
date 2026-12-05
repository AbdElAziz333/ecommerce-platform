package com.aziz.order.model;

import com.aziz.order.dto.request.ShippingAddress;
import com.aziz.order.util.enums.*;
import com.aziz.order.util.exception.ApiException;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "orders")
public class Order extends Auditable {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Version
    private Long version;   // concurrent status changes fail with a 409 instead of overwriting each other

    @Column(nullable = false, unique = true)
    private String orderNumber;

    @Column(nullable = false)
    private Long userId;

    @Embedded
    @AttributeOverride(name = "streetLine", column = @Column(name = "shipping_street_line"))
    @AttributeOverride(name = "city", column = @Column(name = "shipping_city"))
    @AttributeOverride(name = "state", column = @Column(name = "shipping_state"))
    @AttributeOverride(name = "postalCode", column = @Column(name = "shipping_postal_code"))
    private ShippingAddress shippingAddress;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OrderStatus status;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PaymentStatus paymentStatus;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PaymentMethod paymentMethod;

    @Column(nullable = false)
    private BigDecimal subtotal;

    @Column(nullable = false)
    private BigDecimal shippingAmount;

    @Column(nullable = false)
    private BigDecimal totalAmount;

    @Column(length = 1000)
    private String notes;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<OrderItem> items = new ArrayList<>();

    /** The only way to create an order; totals are always computed here. */
    public static Order place(Long userId, ShippingAddress address, PaymentMethod method,
                              BigDecimal shippingAmount, String notes, List<OrderItem> items) {
        Order o = new Order();
        o.userId = userId;
        o.shippingAddress = address;
        o.paymentMethod = method;
        o.shippingAmount = shippingAmount;
        o.notes = notes;
        o.status = OrderStatus.PENDING;
        o.paymentStatus = PaymentStatus.PENDING;
        o.orderNumber = "ORD-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase();

        items.forEach(i -> i.attachTo(o));
        o.items.addAll(items);
        o.subtotal = items.stream().map(OrderItem::lineTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
        o.totalAmount = o.subtotal.add(shippingAmount);
        return o;
    }

    public void changeStatus(OrderStatus next) {
        if (!status.canMoveTo(next)) {
            throw ApiException.badRequest("Cannot change order status from " + status + " to " + next);
        }

        status = next;
    }
}