package com.tomato.delivery.rider;

import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.*;

public interface RiderLocationRepository extends JpaRepository<RiderLocation, Long> {

    // online riders inside the radius, nearest first
    @Query(value = """
            SELECT * FROM rider_location
            WHERE last_seen >= :since
              AND lat BETWEEN :lat - :latGap AND :lat + :latGap
              AND lng BETWEEN :lng - :lngGap AND :lng + :lngGap
              AND ST_Distance_Sphere(POINT(lng, lat), POINT(:lng, :lat)) <= :meters
            ORDER BY ST_Distance_Sphere(POINT(lng, lat), POINT(:lng, :lat))
            """, nativeQuery = true)
    List<RiderLocation> findNearby(double lat, double lng, double latGap, double lngGap,
                                   double meters, Instant since);
}
