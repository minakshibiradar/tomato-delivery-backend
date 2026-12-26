package com.tomato.delivery.order;

import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OfferRepository extends JpaRepository<Offer, Long> {
    List<Offer> findByOrderIdAndState(Long orderId, Offer.State state);
    List<Offer> findByRiderIdAndStateAndExpiresAtAfter(Long riderId, Offer.State state, Instant now);
    boolean existsByOrderIdAndRiderIdAndExpiresAtAfter(Long orderId, Long riderId, Instant time);
}
