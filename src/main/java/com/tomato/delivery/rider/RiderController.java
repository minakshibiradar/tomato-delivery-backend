package com.tomato.delivery.rider;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/riders")
public class RiderController {

    record Ping(@NotNull @DecimalMin("-90") @DecimalMax("90") Double lat,
                @NotNull @DecimalMin("-180") @DecimalMax("180") Double lng) {}

    private final RiderLocationRepository locations;

    public RiderController(RiderLocationRepository locations) {
        this.locations = locations;
    }

    @PostMapping("/{id}/location")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void ping(@PathVariable Long id, @Valid @RequestBody Ping ping, Authentication auth) {
        boolean isRider = auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_RIDER"));
        if (!isRider || !auth.getName().equals(id.toString()))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not your rider account");

        RiderLocation location = new RiderLocation();
        location.riderId = id;
        location.lat = ping.lat();
        location.lng = ping.lng();
        location.lastSeen = Instant.now();
        locations.save(location);
    }
}
