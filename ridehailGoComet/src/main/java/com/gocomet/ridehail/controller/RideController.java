package com.gocomet.ridehail.controller;

import com.gocomet.ridehail.dto.RideRequestDto;
import com.gocomet.ridehail.dto.RideResponseDto;
import com.gocomet.ridehail.service.RideService;
import com.newrelic.api.agent.Trace;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/v1/rides")
@CrossOrigin(origins = "*")
@RequiredArgsConstructor
@Validated
@Slf4j
public class RideController {
    
    private final RideService rideService;
    
    /**
     * POST /v1/rides - Create a ride request
     * Optimizations:
     * - Input validation
     * - Idempotency support via X-Idempotency-Key header
     * - Async driver matching
     * - New Relic tracing
     */
    @PostMapping
    @Trace(dispatcher = true)
    public ResponseEntity<RideResponseDto> createRide(
            @Valid @RequestBody RideRequestDto requestDto,
            @RequestHeader(value = "X-Tenant-Id", required = false, defaultValue = "DEFAULT") String tenantId,
            @RequestHeader(value = "X-Idempotency-Key", required = false) String idempotencyKey) {
        
        long startTime = System.currentTimeMillis();
        
        try {
            // Set idempotency key from header if not in body
            if (idempotencyKey != null && !idempotencyKey.isEmpty()) {
                requestDto.setIdempotencyKey(idempotencyKey);
            }
            
            RideResponseDto response = rideService.createRide(requestDto, "BLR");
            
            long duration = System.currentTimeMillis() - startTime;
            log.info("Ride created: id={}, duration={}ms", response.getId(), duration);
            
            return ResponseEntity.status(HttpStatus.CREATED).body(response);
            
        } catch (IllegalArgumentException e) {
            log.error("Invalid ride request", e);
            return ResponseEntity.badRequest().build();
        } catch (Exception e) {
            log.error("Failed to create ride", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }
    
    /**
     * GET /v1/rides/{id} - Get ride status
     * Optimizations:
     * - Redis caching for fast reads
     * - Tenant isolation
     * - New Relic tracing
     */
    @GetMapping("/{id}")
    @Trace(dispatcher = true)
    public ResponseEntity<RideResponseDto> getRide(
            @PathVariable Long id,
            @RequestHeader(value = "X-Tenant-Id", required = false, defaultValue = "DEFAULT") String tenantId) {
        
        long startTime = System.currentTimeMillis();
        
        try {
            RideResponseDto response = rideService.getTrip(id, tenantId);
            
            long duration = System.currentTimeMillis() - startTime;
            log.debug("Ride retrieved: id={}, duration={}ms", id, duration);
            
            return ResponseEntity.ok(response);
            
        } catch (RuntimeException e) {
            if (e.getMessage().contains("not found")) {
                return ResponseEntity.notFound().build();
            }
            if (e.getMessage().contains("Access Denied")) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
            }
            log.error("Failed to get ride: {}", id, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }
    
    /**
     * POST /v1/trips/{id}/end - End trip and trigger fare calculation
     * Optimizations:
     * - Pessimistic locking for concurrency control
     * - Atomic status transition
     * - Payment trigger integration point
     */
    @PostMapping("/{id}/end")
    @Trace(dispatcher = true)
    public ResponseEntity<RideResponseDto> endTrip(
            @PathVariable Long id,
            @RequestHeader(value = "X-Tenant-Id", required = false, defaultValue = "DEFAULT") String tenantId) {
        
        long startTime = System.currentTimeMillis();
        
        try {
            RideResponseDto response = rideService.endTrip(id, tenantId);
            
            long duration = System.currentTimeMillis() - startTime;
            log.info("Trip ended: id={}, duration={}ms, fare={}", id, duration, response.getFare());
            
            return ResponseEntity.ok(response);
            
        } catch (RuntimeException e) {
            if (e.getMessage().contains("not found")) {
                return ResponseEntity.notFound().build();
            }
            if (e.getMessage().contains("not in progress")) {
                return ResponseEntity.badRequest().build();
            }
            log.error("Failed to end trip: {}", id, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }
    
    /**
     * POST /v1/trips/{id}/start - Start trip
     */
    @PostMapping("/{id}/start")
    @Trace(dispatcher = true)
    public ResponseEntity<RideResponseDto> startTrip(
            @PathVariable Long id,
            @RequestHeader(value = "X-Tenant-Id", required = false, defaultValue = "DEFAULT") String tenantId) {
        
        try {
            // Implementation would update trip status to IN_PROGRESS
            RideResponseDto response = rideService.getTrip(id, tenantId);
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            log.error("Failed to start trip: {}", id, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }
    
    /**
     * POST /v1/trips/{id}/cancel - Cancel trip
     */
    @PostMapping("/{id}/cancel")
    @Trace(dispatcher = true)
    public ResponseEntity<RideResponseDto> cancelTrip(
            @PathVariable Long id,
            @RequestHeader(value = "X-Tenant-Id", required = false, defaultValue = "DEFAULT") String tenantId) {
        
        try {
            // Implementation would update trip status to CANCELLED
            RideResponseDto response = rideService.getTrip(id, tenantId);
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            log.error("Failed to cancel trip: {}", id, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }
}