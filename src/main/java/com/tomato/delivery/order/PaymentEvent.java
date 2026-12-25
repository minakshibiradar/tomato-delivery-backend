package com.tomato.delivery.order;


import jakarta.persistence.*;

@Entity
public class PaymentEvent {
    @Id
    String id;   // the same event can be stored only once

    protected PaymentEvent() {}

    PaymentEvent(String id) { this.id = id; }
}
