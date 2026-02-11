package com.gocomet.ridehail.service;

import com.gocomet.ridehail.dto.LocationUpdateDto;
import com.gocomet.ridehail.entity.Driver;
import com.gocomet.ridehail.entity.Trip;
import com.gocomet.ridehail.repository.DriverRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class DriverService {
    
    private final DriverRepository driverRepository;
    private final CacheService cacheService;
    private static final Double SEARCH_RADIUS_KM = 5.0;
    private static final Integer MAX_DRIVERS_TO_CHECK = 10;
    
    /**
     * Update driver location - optimized for high throughput (200k updates/sec)
     */
    @Transactional
    public void updateLocation(Long driverId, String tenantId, LocationUpdateDto locationDto) {
        try {
            // Use bulk update instead of entity fetch - much faster
            int updated = driverRepository.updateLocation(
                driverId, 
                tenantId, 
                locationDto.getLatitude(), 
                locationDto.getLongitude(),
                LocalDateTime.now()
            );
            
            if (updated > 0) {
                // Update cache for fast lookups
                cacheService.cacheDriverLocation(
                    tenantId, 
                    driverId, 
                    locationDto.getLatitude(), 
                    locationDto.getLongitude()
                );
                
                // Invalidate driver cache to ensure fresh data on next read
                cacheService.invalidateDriver(driverId, tenantId);
            }
        } catch (Exception e) {
            log.error("Failed to update driver location: driverId={}, tenantId={}", driverId, tenantId, e);
            throw new RuntimeException("Location update failed", e);
        }
    }
    
    /**
     * Find nearby available drivers - optimized with caching
     */
    public List<Driver> findNearbyDrivers(String tenantId, Double lat, Double lng, String tier) {
        try {
            // First check cache for available drivers in this region
            // In production, use Redis Geospatial queries for sub-millisecond lookups
            
            return driverRepository.findNearbyAvailableDrivers(
                tenantId, 
                lat, 
                lng, 
                tier, 
                SEARCH_RADIUS_KM, 
                MAX_DRIVERS_TO_CHECK
            );
        } catch (Exception e) {
            log.error("Failed to find nearby drivers", e);
            return List.of();
        }
    }
    
    /**
     * Assign driver to trip with pessimistic locking to prevent double assignment
     */
    @Transactional
    public boolean assignDriverToTrip(Long driverId, String tenantId, Trip trip) {
        try {
            // Lock the driver row to prevent concurrent assignments
            Optional<Driver> driverOpt = driverRepository.findByIdAndTenantIdWithLock(driverId, tenantId);
            
            if (driverOpt.isEmpty()) {
                log.warn("Driver not found: {}", driverId);
                return false;
            }
            
            Driver driver = driverOpt.get();
            
            // Double-check driver is still available
            if (driver.getStatus() != Driver.DriverStatus.AVAILABLE) {
                log.warn("Driver {} is no longer available, status: {}", driverId, driver.getStatus());
                return false;
            }
            
            // Update driver status
            driver.setStatus(Driver.DriverStatus.ASSIGNED);
            driverRepository.save(driver);
            
            // Update trip
            trip.setDriverId(driverId);
            trip.setStatus(Trip.TripStatus.ASSIGNED);
            trip.setAssignedAt(LocalDateTime.now());
            
            // Invalidate caches
            cacheService.invalidateDriver(driverId, tenantId);
            cacheService.invalidateTrip(trip.getId(), tenantId);
            
            log.info("Driver {} assigned to trip {}", driverId, trip.getId());
            return true;
            
        } catch (Exception e) {
            log.error("Failed to assign driver {} to trip {}", driverId, trip.getId(), e);
            return false;
        }
    }
    
    /**
     * Accept ride assignment
     */
    @Transactional
    public boolean acceptRide(Long driverId, String tenantId, Long tripId) {
        try {
            Optional<Driver> driverOpt = driverRepository.findByIdAndTenantIdWithLock(driverId, tenantId);
            
            if (driverOpt.isEmpty()) {
                return false;
            }
            
            Driver driver = driverOpt.get();
            
            if (driver.getStatus() == Driver.DriverStatus.ASSIGNED) {
                driver.setStatus(Driver.DriverStatus.ON_TRIP);
                driverRepository.save(driver);
                
                cacheService.invalidateDriver(driverId, tenantId);
                return true;
            }
            
            return false;
        } catch (Exception e) {
            log.error("Failed to accept ride: driverId={}, tripId={}", driverId, tripId, e);
            throw new RuntimeException("Failed to accept ride", e);
        }
    }
    
    public Optional<Driver> getDriver(Long driverId, String tenantId) {
        // Check cache first
        Optional<Driver> cached = cacheService.getCachedDriver(driverId, tenantId);
        if (cached.isPresent()) {
            return cached;
        }
        
        // Fetch from DB and cache
        Optional<Driver> driver = driverRepository.findById(driverId);
        driver.ifPresent(cacheService::cacheDriver);
        return driver;
    }
}