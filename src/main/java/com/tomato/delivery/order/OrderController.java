package com.tomato.delivery.order;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.Map;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    record CreateOrder(@NotNull Long restaurantId, @NotNull @Positive BigDecimal total) {}
    record StatusChange(@NotNull OrderStatus status) {}
    record OrderView(Long id, OrderStatus status, BigDecimal total) {}

    private final OrderRepository orders;

    public OrderController(OrderRepository orders) {
        this.orders = orders;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OrderView create(@RequestHeader(value = "Idempotency-Key", required = false) String key,
                            @Valid @RequestBody CreateOrder body, Authentication auth) {
        if (!role(auth).equals("CUSTOMER")) throw error(HttpStatus.FORBIDDEN, "Customers only");
        if (key == null || key.isBlank()) throw error(HttpStatus.BAD_REQUEST, "Idempotency-Key required");

        Long customerId = Long.valueOf(auth.getName());
        var existing = orders.findByCustomerIdAndIdempotencyKey(customerId, key);
        if (existing.isPresent()) return view(existing.get());

        Order o = new Order();
        o.customerId = customerId;
        o.restaurantId = body.restaurantId();
        o.total = body.total();
        o.idempotencyKey = key;
        try {
            return view(orders.saveAndFlush(o));
        } catch (DataIntegrityViolationException e) {   // same request arrived twice at once
            return view(orders.findByCustomerIdAndIdempotencyKey(customerId, key).orElseThrow(() -> e));
        }
    }

    @GetMapping("/{id}")
    public OrderView get(@PathVariable Long id, Authentication auth) {
        return view(find(id, auth));
    }

    @PostMapping("/{id}/status")
    public OrderView changeStatus(@PathVariable Long id, @Valid @RequestBody StatusChange body,
                                  Authentication auth) {
        Order o = find(id, auth);
        if (!o.status.canMove(body.status(), role(auth)))
            throw error(HttpStatus.CONFLICT, "Transition not allowed");
        if (body.status() == OrderStatus.ACCEPTED && !o.paid)
            throw error(HttpStatus.CONFLICT, "Order is not paid");
        o.status = body.status();
        return view(orders.save(o));
    }

    @ExceptionHandler(OptimisticLockingFailureException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    Map<String, Object> conflict() {
        return Map.of("error", Map.of("code", "CONFLICT", "message", "Order changed, retry"));
    }

    // only people connected to the order (or an admin) can see it
    private Order find(Long id, Authentication auth) {
        Long me = Long.valueOf(auth.getName());
        return orders.findById(id)
                .filter(o -> switch (role(auth)) {
                    case "CUSTOMER" -> me.equals(o.customerId);
                    case "RESTAURANT" -> me.equals(o.restaurantId);
                    case "RIDER" -> me.equals(o.riderId);
                    case "ADMIN" -> true;
                    default -> false;
                })
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Order not found"));
    }

    private static String role(Authentication auth) {
        return auth.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(a -> a.startsWith("ROLE_"))
                .map(a -> a.substring(5))
                .findFirst().orElse("");
    }

    private static OrderView view(Order o) {
        return new OrderView(o.id, o.status, o.total);
    }

    private static ResponseStatusException error(HttpStatus status, String message) {
        return new ResponseStatusException(status, message);
    }
}
