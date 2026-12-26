package com.tomato.delivery.order;


import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "dispatch_offer")
public class Offer {
    enum State { PENDING, ACCEPTED, EXPIRED }

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;
    Long orderId;
    Long riderId;
    Instant expiresAt;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    State state = State.PENDING;
}
