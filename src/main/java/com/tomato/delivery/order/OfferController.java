package com.tomato.delivery.order;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import com.tomato.delivery.repository.UserRepository;

@RestController
@RequestMapping("/api/riders/{id}/offers")
public class OfferController {

    record OfferView(@JsonProperty("offer_id") Long offerId, @JsonProperty("order_id") Long orderId) {}

    private final OrderRepository orders;
    private final OfferRepository offers;
    private final UserRepository users;

    public OfferController(OrderRepository orders, OfferRepository offers, UserRepository users) {
        this.orders = orders;
        this.offers = offers;
        this.users = users;
    }

    @GetMapping
    public Map<String, List<OfferView>> list(@PathVariable Long id, Authentication auth) {
        check(id, auth);
        return Map.of("offers", offers
                .findByRiderIdAndStateAndExpiresAtAfter(id, Offer.State.PENDING, Instant.now())
                .stream().map(o -> new OfferView(o.id, o.orderId)).toList());
    }

    @PostMapping("/{offerId}/accept")
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void accept(@PathVariable Long id, @PathVariable Long offerId, Authentication auth) {
        check(id, auth);
        var rider = users.lockById(id).orElseThrow();   // one accept at a time per rider
        Long orderId = offers.findById(offerId)
                .filter(o -> o.riderId.equals(id))
                .map(o -> o.orderId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Offer not found"));
        Order order = orders.lockById(orderId).orElseThrow();   // one rider at a time per order
        Offer offer = offers.findById(offerId).orElseThrow();
        offers.flush();

        if (offer.state != Offer.State.PENDING || offer.expiresAt.isBefore(Instant.now())
                || order.status != OrderStatus.READY || order.riderId != null
                || orders.countByRiderIdAndStatusIn(id, Dispatcher.ACTIVE) >= rider.getCapacity())
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Offer no longer available");

        offer.state = Offer.State.ACCEPTED;
        order.riderId = id;
    }

    private void check(Long id, Authentication auth) {
        boolean isRider = auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_RIDER"));
        if (!isRider || !auth.getName().equals(id.toString()))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not your rider account");
    }
}
