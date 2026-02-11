package com.gocomet.ridehail.dto;

import lombok.Data;
import jakarta.validation.constraints.*;

@Data
public class RideRequestDto {
    @NotNull(message = "Rider ID is required")
    private Long riderId;
    
    @NotNull(message = "Pickup latitude is required")
    @DecimalMin(value = "-90.0", message = "Invalid latitude")
    @DecimalMax(value = "90.0", message = "Invalid latitude")
    private Double pickupLat;
    
    @NotNull(message = "Pickup longitude is required")
    @DecimalMin(value = "-180.0", message = "Invalid longitude")
    @DecimalMax(value = "180.0", message = "Invalid longitude")
    private Double pickupLng;
    
    @NotNull(message = "Dropoff latitude is required")
    private Double dropoffLat;
    
    @NotNull(message = "Dropoff longitude is required")
    private Double dropoffLng;
    
    @NotBlank(message = "Tier is required")
    @Pattern(regexp = "ECONOMY|PREMIUM|LUXURY", message = "Invalid tier")
    private String tier;
    
    @NotBlank(message = "Payment method is required")
    private String paymentMethod;
    
    private String idempotencyKey; // For idempotent requests
}