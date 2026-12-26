package com.tomato.delivery.rider;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(indexes = @Index(columnList = "lat, lng"))
public class RiderLocation {
    @Id
    Long riderId;
    double lat;
    double lng;
    Instant lastSeen;
}
