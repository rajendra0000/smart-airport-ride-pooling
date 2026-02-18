package com.smartairport.shared.dto;

import com.smartairport.shared.domain.ServiceType;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * Data Transfer Object for ride requests.
 * Used across services for consistent API communication.
 */
public record RideRequestDTO(

        @NotNull(message = "Rider name is required")
        String riderName,

        String riderPhone,

        @NotNull(message = "Pickup latitude is required")
        Double pickupLatitude,

        @NotNull(message = "Pickup longitude is required")
        Double pickupLongitude,

        @NotNull(message = "Dropoff latitude is required")
        Double dropoffLatitude,

        @NotNull(message = "Dropoff longitude is required")
        Double dropoffLongitude,

        @Min(value = 1, message = "At least 1 passenger required")
        @Max(value = 8, message = "Maximum 8 passengers")
        int passengers,

        @Min(value = 0, message = "Luggage TCU must be non-negative")
        int luggageTcu,

        @NotNull(message = "Service type is required")
        ServiceType serviceType
) {
}
