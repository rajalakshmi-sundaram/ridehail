package com.gocomet.ridehail.controller;

import com.gocomet.ridehail.dto.LocationUpdateDto;
import com.gocomet.ridehail.service.DriverService;
import com.newrelic.api.agent.Trace;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/v1/drivers")
@CrossOrigin(origins = "*")
@RequiredArgsConstructor
@Validated
@Slf4j
public class DriverController {
    
    private final DriverService driverService;
    
    /**
     * POST /v1/drivers/{id}/location - Send driver location updates
     * Critical path - must handle 200k updates/sec
     * 
     * Optimizations:
     * - Bulk update query (no entity fetch)
     * - Async cache update
     * - Minimal validation
     * - No response body needed
     */
    @PostMapping("/{id}/location")
    @Trace(dispatcher = true)
    public ResponseEntity<Void> updateLocation(
            @PathVariable Long id,
            @Valid @RequestBody LocationUpdateDto locationDto,
            @RequestHeader(value = "X-Tenant-Id", required = false, defaultValue = "DEFAULT") String tenantId) {
        
        try {
            driverService.updateLocation(id, tenantId, locationDto);
            return ResponseEntity.noContent().build();
            
        } catch (Exception e) {
            log.error("Failed to update driver location: driverId={}", id, e);
            return ResponseEntity.internalServerError().build();
        }
    }
    
    /**
     * POST /v1/drivers/{id}/accept - Accept ride assignment
     * 
     * Optimizations:
     * - Pessimistic locking to prevent double-accept
     * - Status validation
     * - Cache invalidation
     */
    @PostMapping("/{id}/accept")
    @Trace(dispatcher = true)
    public ResponseEntity<Map<String, Object>> acceptRide(
            @PathVariable Long id,
            @RequestParam Long tripId,
            @RequestHeader(value = "X-Tenant-Id", required = false, defaultValue = "DEFAULT") String tenantId) {
        
        long startTime = System.currentTimeMillis();
        
        try {
            boolean accepted = driverService.acceptRide(id, tenantId, tripId);
            
            long duration = System.currentTimeMillis() - startTime;
            
            if (accepted) {
                log.info("Driver {} accepted trip {}, duration={}ms", id, tripId, duration);
                return ResponseEntity.ok(Map.of(
                    "success", true,
                    "message", "Ride accepted",
                    "driverId", id,
                    "tripId", tripId
                ));
            } else {
                log.warn("Driver {} failed to accept trip {} (not in correct state)", id, tripId);
                return ResponseEntity.badRequest().body(Map.of(
                    "success", false,
                    "message", "Driver not in correct state to accept ride"
                ));
            }
            
        } catch (Exception e) {
            log.error("Failed to accept ride: driverId={}, tripId={}", id, tripId, e);
            return ResponseEntity.internalServerError().body(Map.of(
                "success", false,
                "message", "Internal error"
            ));
        }
    }
    
    /**
     * POST /v1/drivers/{id}/decline - Decline ride assignment
     */
    @PostMapping("/{id}/decline")
    @Trace(dispatcher = true)
    public ResponseEntity<Map<String, Object>> declineRide(
            @PathVariable Long id,
            @RequestParam Long tripId,
            @RequestHeader(value = "X-Tenant-Id", required = false, defaultValue = "DEFAULT") String tenantId) {
        
        try {
            // Implementation would update driver status and reassign trip
            log.info("Driver {} declined trip {}", id, tripId);
            return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Ride declined"
            ));
            
        } catch (Exception e) {
            log.error("Failed to decline ride: driverId={}, tripId={}", id, tripId, e);
            return ResponseEntity.internalServerError().body(Map.of(
                "success", false,
                "message", "Internal error"
            ));
        }
    }
    
    /**
     * GET /v1/drivers/{id} - Get driver details
     */
    @GetMapping("/{id}")
    @Trace(dispatcher = true)
    public ResponseEntity<?> getDriver(
            @PathVariable Long id,
            @RequestHeader(value = "X-Tenant-Id", required = false, defaultValue = "DEFAULT") String tenantId) {
        
        try {
            return driverService.getDriver(id, tenantId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
                
        } catch (Exception e) {
            log.error("Failed to get driver: {}", id, e);
            return ResponseEntity.internalServerError().build();
        }
    }
}