package com.gocomet.ridehail.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gocomet.ridehail.entity.Driver;
import com.gocomet.ridehail.entity.Trip;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class CacheService {
    
    private final RedisTemplate<String, Object> redisTemplate;
    private final ObjectMapper objectMapper;
    
    private static final Duration TRIP_CACHE_TTL = Duration.ofMinutes(30);
    private static final Duration DRIVER_LOCATION_TTL = Duration.ofSeconds(10);
    private static final Duration DRIVER_CACHE_TTL = Duration.ofMinutes(5);
    
    // Helper to log errors without huge stack traces if Redis is down
    private void handleRedisError(String action, Exception e) {
        if (e instanceof RedisConnectionFailureException) {
            log.warn("Redis is unavailable. Skipping {}. (Cause: Connection Refused)", action);
        } else {
            log.error("Redis error during {}: {}", action, e.getMessage());
        }
    }

    // Trip caching
    public void cacheTrip(Trip trip) {
        String key = getTripKey(trip.getId(), trip.getTenantId());
        try {
            redisTemplate.opsForValue().set(key, trip, TRIP_CACHE_TTL);
        } catch (Exception e) {
            handleRedisError("cacheTrip", e);
        }
    }
    
    public Optional<Trip> getCachedTrip(Long tripId, String tenantId) {
        String key = getTripKey(tripId, tenantId);
        try {
            Object cached = redisTemplate.opsForValue().get(key);
            if (cached instanceof Trip) {
                return Optional.of((Trip) cached);
            }
        } catch (Exception e) {
            handleRedisError("getCachedTrip", e);
        }
        return Optional.empty();
    }
    
    public void invalidateTrip(Long tripId, String tenantId) {
        try {
            String key = getTripKey(tripId, tenantId);
            redisTemplate.delete(key);
        } catch (Exception e) {
            handleRedisError("invalidateTrip", e);
        }
    }
    
    // Driver location caching using Redis Geospatial
    public void cacheDriverLocation(String tenantId, Long driverId, Double lat, Double lng) {
        String geoKey = getDriverGeoKey(tenantId);
        try {
            redisTemplate.opsForGeo().add(geoKey, new org.springframework.data.geo.Point(lng, lat), driverId.toString());
            redisTemplate.expire(geoKey, DRIVER_LOCATION_TTL);
        } catch (Exception e) {
            handleRedisError("cacheDriverLocation", e);
        }
    }
    
    public void cacheDriver(Driver driver) {
        String key = getDriverKey(driver.getId(), driver.getTenantId());
        try {
            redisTemplate.opsForValue().set(key, driver, DRIVER_CACHE_TTL);
        } catch (Exception e) {
            handleRedisError("cacheDriver", e);
        }
    }
    
    public Optional<Driver> getCachedDriver(Long driverId, String tenantId) {
        String key = getDriverKey(driverId, tenantId);
        try {
            Object cached = redisTemplate.opsForValue().get(key);
            if (cached instanceof Driver) {
                return Optional.of((Driver) cached);
            }
        } catch (Exception e) {
            handleRedisError("getCachedDriver", e);
        }
        return Optional.empty();
    }
    
    public void invalidateDriver(Long driverId, String tenantId) {
        try {
            String key = getDriverKey(driverId, tenantId);
            redisTemplate.delete(key);
        } catch (Exception e) {
            handleRedisError("invalidateDriver", e);
        }
    }
    
    public void cacheAvailableDrivers(String tenantId, String tier, List<Long> driverIds) {
        String key = getAvailableDriversKey(tenantId, tier);
        try {
            redisTemplate.delete(key);
            if (!driverIds.isEmpty()) {
                redisTemplate.opsForSet().add(key, driverIds.toArray());
                redisTemplate.expire(key, Duration.ofSeconds(30));
            }
        } catch (Exception e) {
            handleRedisError("cacheAvailableDrivers", e);
        }
    }
    
    public Set<Long> getCachedAvailableDrivers(String tenantId, String tier) {
        String key = getAvailableDriversKey(tenantId, tier);
        try {
            Set<Object> members = redisTemplate.opsForSet().members(key);
            if (members != null) {
                return members.stream()
                    .map(obj -> Long.valueOf(obj.toString()))
                    .collect(Collectors.toSet());
            }
        } catch (Exception e) {
            handleRedisError("getCachedAvailableDrivers", e);
        }
        return Set.of();
    }
    
    // Key generation methods
    private String getTripKey(Long tripId, String tenantId) {
        return String.format("trip:%s:%d", tenantId, tripId);
    }
    
    private String getDriverKey(Long driverId, String tenantId) {
        return String.format("driver:%s:%d", tenantId, driverId);
    }
    
    private String getDriverGeoKey(String tenantId) {
        return String.format("driver:geo:%s", tenantId);
    }
    
    private String getAvailableDriversKey(String tenantId, String tier) {
        return String.format("drivers:available:%s:%s", tenantId, tier);
    }
}