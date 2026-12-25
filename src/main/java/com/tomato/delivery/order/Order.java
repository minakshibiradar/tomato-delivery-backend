package com.tomato.delivery.order;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "orders", uniqueConstraints =
@UniqueConstraint(columnNames = {"customerId", "idempotencyKey"}))
public class Order {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;
    Long customerId;
    Long restaurantId;
    Long riderId;
    String idempotencyKey;
    BigDecimal total;
    boolean paid;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    OrderStatus status = OrderStatus.PLACED;

    @Version
    Long version;   // stops two updates overwriting each other
}
