package com.tomato.delivery.order;
public enum OrderStatus {
    PLACED, ACCEPTED, READY, PICKED_UP, DELIVERED, CANCELLED;

    // which role may move an order from this status to the next one
    public boolean canMove(OrderStatus next, String role) {
        if (next == CANCELLED) {
            return switch (role) {
                case "CUSTOMER" -> this == PLACED;
                case "RESTAURANT" -> this == PLACED || this == ACCEPTED;
                case "ADMIN" -> this == PLACED || this == ACCEPTED || this == READY;
                default -> false;
            };
        }
        return (this == PLACED && next == ACCEPTED && role.equals("RESTAURANT"))
                || (this == ACCEPTED && next == READY && role.equals("RESTAURANT"))
                || (this == READY && next == PICKED_UP && role.equals("RIDER"))
                || (this == PICKED_UP && next == DELIVERED && role.equals("RIDER"));
    }
}
