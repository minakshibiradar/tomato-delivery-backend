package com.tomato.delivery.order;

import java.time.Instant;
import java.util.List;

import com.tomato.delivery.repository.UserRepository;
import com.tomato.delivery.rider.RiderLocationRepository;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.*;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

@Configuration
@EnableScheduling
public class Dispatcher {
    static final List<OrderStatus> ACTIVE = List.of(OrderStatus.READY, OrderStatus.PICKED_UP);

    private final OrderRepository orders;
    private final OfferRepository offers;
    private final UserRepository users;
    private final RiderLocationRepository locations;
    private final TransactionTemplate tx;

    public Dispatcher(OrderRepository orders, OfferRepository offers, UserRepository users,
                      RiderLocationRepository locations, PlatformTransactionManager manager) {
        this.orders = orders;
        this.offers = offers;
        this.users = users;
        this.locations = locations;
        this.tx = new TransactionTemplate(manager);
        tx.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
    }

    @Scheduled(fixedDelay = 1000)
    void run() {
        for (Order o : orders.findByStatusAndRiderIdIsNull(OrderStatus.READY))
            tx.executeWithoutResult(s -> dispatch(o.id));
    }

    private void dispatch(Long orderId) {
        Order order = orders.lockById(orderId).orElseThrow();
        if (order.status != OrderStatus.READY || order.riderId != null) return;

        Instant now = Instant.now();
        for (Offer offer : offers.findByOrderIdAndState(orderId, Offer.State.PENDING)) {
            if (offer.expiresAt.isAfter(now)) return;   // still waiting for an answer
            offer.state = Offer.State.EXPIRED;
        }

        var restaurant = users.findById(order.restaurantId).orElse(null);
        if (restaurant == null || restaurant.getLat() == null) return;

        double lat = restaurant.getLat(), lng = restaurant.getLng(), meters = 5000;
        double latGap = meters / 111000, lngGap = latGap / Math.cos(Math.toRadians(lat));

        for (Long riderId : locations.findNearby(lat, lng, latGap, lngGap, meters, now.minusSeconds(60))) {
            var rider = users.findById(riderId).orElseThrow();
            if (offers.existsByOrderIdAndRiderIdAndExpiresAtAfter(orderId, riderId, now.minusSeconds(300))
                    || !offers.findByRiderIdAndStateAndExpiresAtAfter(riderId, Offer.State.PENDING, now).isEmpty()
                    || orders.countByRiderIdAndStatusIn(riderId, ACTIVE) >= rider.getCapacity())
                continue;

            Offer offer = new Offer();
            offer.orderId = orderId;
            offer.riderId = riderId;
            offer.expiresAt = now.plusSeconds(30);
            offers.save(offer);
            return;
        }
    }
}
