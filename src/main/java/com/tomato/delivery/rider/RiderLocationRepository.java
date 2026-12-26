package com.tomato.delivery.rider;

import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.*;

public interface RiderLocationRepository extends JpaRepository<RiderLocation, Long> {

    // online riders inside the radius, nearest first
    @Query(value = """
        SELECT rider_id FROM (
            SELECT rider_id,
                   12742000 * ASIN(SQRT(
                       POW(SIN(RADIANS(lat - :lat) / 2), 2) +
                       COS(RADIANS(:lat)) * COS(RADIANS(lat)) *
                       POW(SIN(RADIANS(lng - :lng) / 2), 2))) AS distance
            FROM rider_location
            WHERE last_seen >= :since
              AND lat BETWEEN :lat - :latGap AND :lat + :latGap
              AND lng BETWEEN :lng - :lngGap AND :lng + :lngGap
        ) nearby
        WHERE distance <= :meters
        ORDER BY distance
        """, nativeQuery = true)
    List<Long> findNearby(double lat, double lng, double latGap, double lngGap,
                          double meters, Instant since);
}
