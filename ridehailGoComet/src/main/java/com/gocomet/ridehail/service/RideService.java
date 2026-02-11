package com.gocomet.ridehail.service;

import com.gocomet.ridehail.dto.RideRequestDto;
import com.gocomet.ridehail.dto.RideResponseDto;
import com.gocomet.ridehail.entity.Driver;
import com.gocomet.ridehail.entity.Trip;
import com.gocomet.ridehail.repository.TripRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

@Service
@RequiredArgsConstructor
@Slf4j
public class RideService {
    
    private final TripRepository tripRepository;
    private final DriverService driverService;
    private final CacheService cacheService;
    private final NotificationService notificationService;
    
    /**
     * Create ride request with idempotency support
     */
    @Transactional
    public RideResponseDto createRide(RideRequestDto requestDto, String tenantId) {
        try {
            // Handle idempotency
            String idempotencyKey = requestDto.getIdempotencyKey();
            if (idempotencyKey != null && !idempotencyKey.isEmpty()) {
                Optional<Trip> existing = tripRepository.findByIdempotencyKeyAndTenantId(idempotencyKey, tenantId);
                if (existing.isPresent()) {
                    log.info("Duplicate request detected, returning existing trip: {}", existing.get().getId());
                    return mapToResponseDto(existing.get());
                }
            } else {
                // Generate idempotency key
                idempotencyKey = UUID.randomUUID().toString();
            }
            
            // Create trip entity
            Trip trip = new Trip();
            trip.setTenantId(tenantId);
            trip.setRiderId(requestDto.getRiderId());
            trip.setPickupLat(requestDto.getPickupLat());
            trip.setPickupLng(requestDto.getPickupLng());
            trip.setDropoffLat(requestDto.getDropoffLat());
            trip.setDropoffLng(requestDto.getDropoffLng());
            trip.setTier(requestDto.getTier());
            trip.setPaymentMethod(requestDto.getPaymentMethod());
            trip.setStatus(Trip.TripStatus.REQUESTED);
            trip.setIdempotencyKey(idempotencyKey);
            
            // Calculate surge pricing based on demand
            Double surgePricing = calculateSurgePricing(tenantId, requestDto.getPickupLat(), requestDto.getPickupLng());
            trip.setSurgePricing(surgePricing);
            
            // Estimate fare
            Double estimatedFare = calculateEstimatedFare(
                requestDto.getPickupLat(), 
                requestDto.getPickupLng(),
                requestDto.getDropoffLat(),
                requestDto.getDropoffLng(),
                requestDto.getTier(),
                surgePricing
            );
            trip.setFare(estimatedFare);
            
            // Save trip
            trip = tripRepository.save(trip);
            cacheService.cacheTrip(trip);
            
            log.info("Created trip: id={}, riderId={}, fare={}, surge={}", 
                trip.getId(), trip.getRiderId(), trip.getFare(), trip.getSurgePricing());
            
            // Asynchronously find and assign driver
            Trip finalTrip = trip;
            findAndAssignDriver(finalTrip);
            
            return mapToResponseDto(trip);
            
        } catch (Exception e) {
            log.error("Failed to create ride", e);
            throw new RuntimeException("Failed to create ride: " + e.getMessage());
        }
    }
    
    /**
     * Asynchronously find and assign driver (target: <1s p95)
     */
    @Async
    public CompletableFuture<Void> findAndAssignDriver(Trip trip) {
        try {
            log.info("Searching for driver for trip: {}", trip.getId());
            
            // Update status to SEARCHING
            trip.setStatus(Trip.TripStatus.SEARCHING);
            tripRepository.save(trip);
            cacheService.invalidateTrip(trip.getId(), trip.getTenantId());
            
            // Find nearby available drivers
            List<Driver> nearbyDrivers = driverService.findNearbyDrivers(
                trip.getTenantId(),
                trip.getPickupLat(),
                trip.getPickupLng(),
                trip.getTier()
            );
            
            if (nearbyDrivers.isEmpty()) {
                log.warn("No drivers available for trip: {}", trip.getId());
                trip.setStatus(Trip.TripStatus.REQUESTED);
                tripRepository.save(trip);
                cacheService.invalidateTrip(trip.getId(), trip.getTenantId());
                notificationService.notifyRider(trip.getRiderId(), "No drivers available. Please try again.");
                return CompletableFuture.completedFuture(null);
            }
            
            // Try to assign first available driver
            for (Driver driver : nearbyDrivers) {
                boolean assigned = driverService.assignDriverToTrip(driver.getId(), trip.getTenantId(), trip);
                if (assigned) {
                    tripRepository.save(trip);
                    cacheService.cacheTrip(trip);
                    
                    // Notify both driver and rider
                    notificationService.notifyDriver(driver.getId(), "New ride assigned!");
                    notificationService.notifyRider(trip.getRiderId(), "Driver found! ETA: 5 mins");
                    
                    log.info("Successfully assigned driver {} to trip {}", driver.getId(), trip.getId());
                    return CompletableFuture.completedFuture(null);
                }
            }
            
            log.warn("Failed to assign any driver to trip: {}", trip.getId());
            trip.setStatus(Trip.TripStatus.REQUESTED);
            tripRepository.save(trip);
            
        } catch (Exception e) {
            log.error("Error in driver assignment for trip: {}", trip.getId(), e);
        }
        
        return CompletableFuture.completedFuture(null);
    }
    
    /**
     * Get trip with caching
     */
    public RideResponseDto getTrip(Long tripId, String tenantId) {
        // Check cache first
        Optional<Trip> cached = cacheService.getCachedTrip(tripId, tenantId);
        if (cached.isPresent()) {
            return mapToResponseDto(cached.get());
        }
        
        // Fetch from DB
        Trip trip = tripRepository.findByIdAndTenantId(tripId, tenantId)
            .orElseThrow(() -> new RuntimeException("Trip not found"));
        
        // Cache for future requests
        cacheService.cacheTrip(trip);
        
        return mapToResponseDto(trip);
    }
    
    /**
     * End trip and calculate final fare
     */
    @Transactional
    public RideResponseDto endTrip(Long tripId, String tenantId) {
        // Use pessimistic lock to prevent concurrent updates
        Trip trip = tripRepository.findByIdAndTenantIdWithLock(tripId, tenantId)
            .orElseThrow(() -> new RuntimeException("Trip not found"));
        
        if (trip.getStatus() != Trip.TripStatus.IN_PROGRESS) {
            throw new RuntimeException("Trip is not in progress");
        }
        
        // Update trip status
        trip.setStatus(Trip.TripStatus.COMPLETED);
        trip.setCompletedAt(LocalDateTime.now());
        
        // Recalculate final fare if needed (based on actual distance/time)
        // For now, keeping estimated fare
        
        trip = tripRepository.save(trip);
        
        // Update driver status back to available
        if (trip.getDriverId() != null) {
            Optional<Driver> driverOpt = driverService.getDriver(trip.getDriverId(), tenantId);
            driverOpt.ifPresent(driver -> {
                // Will be updated in separate transaction
                notificationService.notifyDriver(driver.getId(), "Trip completed!");
            });
        }
        
        // Invalidate caches
        cacheService.invalidateTrip(tripId, tenantId);
        
        // Notify rider
        notificationService.notifyRider(trip.getRiderId(), "Trip completed! Total fare: $" + trip.getFare());
        
        log.info("Trip {} ended successfully", tripId);
        
        return mapToResponseDto(trip);
    }
    
    /**
     * Calculate surge pricing based on current demand
     */
    private Double calculateSurgePricing(String tenantId, Double lat, Double lng) {
        // Simplified surge calculation
        // In production: analyze active rides in area, available drivers, time of day, etc.
        
        // For now, return base multiplier with some randomness
        double baseMultiplier = 1.0;
        double randomSurge = Math.random() * 0.5; // 0 to 0.5x additional
        
        // Round to 2 decimals
        return Math.round((baseMultiplier + randomSurge) * 100.0) / 100.0;
    }
    
    /**
     * Calculate estimated fare
     */
    private Double calculateEstimatedFare(Double pickupLat, Double pickupLng, 
                                          Double dropoffLat, Double dropoffLng,
                                          String tier, Double surgePricing) {
        // Calculate distance using Haversine formula
        double distance = calculateDistance(pickupLat, pickupLng, dropoffLat, dropoffLng);
        
        // Base rates per tier (per km)
        double ratePerKm = switch (tier) {
            case "ECONOMY" -> 1.5;
            case "PREMIUM" -> 2.5;
            case "LUXURY" -> 4.0;
            default -> 1.5;
        };
        
        // Base fare
        double baseFare = 5.0;
        
        // Calculate total
        double fare = baseFare + (distance * ratePerKm * surgePricing);
        
        // Round to 2 decimals
        return Math.round(fare * 100.0) / 100.0;
    }
    
    /**
     * Calculate distance between two coordinates (Haversine formula)
     */
    private double calculateDistance(Double lat1, Double lng1, Double lat2, Double lng2) {
        final int EARTH_RADIUS = 6371; // km
        
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2) +
                   Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) *
                   Math.sin(dLng / 2) * Math.sin(dLng / 2);
        
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        
        return EARTH_RADIUS * c;
    }
    
    /**
     * Map Trip entity to response DTO
     */
    private RideResponseDto mapToResponseDto(Trip trip) {
        RideResponseDto dto = new RideResponseDto();
        dto.setId(trip.getId());
        dto.setStatus(trip.getStatus().name());
        dto.setRiderId(trip.getRiderId());
        dto.setDriverId(trip.getDriverId());
        dto.setFare(trip.getFare());
        dto.setSurgePricing(trip.getSurgePricing());
        dto.setTier(trip.getTier());
        dto.setCreatedAt(trip.getCreatedAt());
        dto.setAssignedAt(trip.getAssignedAt());
        dto.setStartedAt(trip.getStartedAt());
        dto.setCompletedAt(trip.getCompletedAt());
        
        // Include driver info if assigned
        if (trip.getDriverId() != null) {
            driverService.getDriver(trip.getDriverId(), trip.getTenantId())
                .ifPresent(driver -> {
                    // Set driver info in DTO
                    // You can create a DriverInfoDto and set it here
                });
        }
        
        return dto;
    }
}