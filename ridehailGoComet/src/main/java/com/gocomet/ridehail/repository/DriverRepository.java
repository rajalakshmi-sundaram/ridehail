package com.gocomet.ridehail.repository;

import com.gocomet.ridehail.entity.Driver;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface DriverRepository extends JpaRepository<Driver, Long> {
    
    // Find nearby available drivers using Haversine formula
    // This is a simplified version - in production, use PostGIS or similar
    @Query(value = """
        SELECT d.* FROM drivers d 
        WHERE d.tenant_id = :tenantId 
        AND d.status = 'AVAILABLE' 
        AND d.tier = :tier
        AND (
            6371 * acos(
                cos(radians(:lat)) * cos(radians(d.current_lat)) * 
                cos(radians(d.current_lng) - radians(:lng)) + 
                sin(radians(:lat)) * sin(radians(d.current_lat))
            )
        ) <= :radiusKm
        ORDER BY (
            6371 * acos(
                cos(radians(:lat)) * cos(radians(d.current_lat)) * 
                cos(radians(d.current_lng) - radians(:lng)) + 
                sin(radians(:lat)) * sin(radians(d.current_lat))
            )
        ) ASC
        LIMIT :limit
        """, nativeQuery = true)
    List<Driver> findNearbyAvailableDrivers(
        @Param("tenantId") String tenantId,
        @Param("lat") Double latitude,
        @Param("lng") Double longitude,
        @Param("tier") String tier,
        @Param("radiusKm") Double radiusKm,
        @Param("limit") Integer limit
    );
    
    // Pessimistic lock for driver assignment
    @Query("SELECT d FROM Driver d WHERE d.id = :id AND d.tenantId = :tenantId")
    Optional<Driver> findByIdAndTenantIdWithLock(@Param("id") Long id, @Param("tenantId") String tenantId);
    
    // Optimistic update for location
    @Modifying
    @Query("UPDATE Driver d SET d.currentLat = :lat, d.currentLng = :lng, d.locationUpdatedAt = :timestamp WHERE d.id = :id AND d.tenantId = :tenantId")
    int updateLocation(@Param("id") Long id, @Param("tenantId") String tenantId, @Param("lat") Double lat, @Param("lng") Double lng, @Param("timestamp") LocalDateTime timestamp);
}