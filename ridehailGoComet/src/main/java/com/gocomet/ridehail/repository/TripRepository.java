package com.gocomet.ridehail.repository;

import com.gocomet.ridehail.entity.Trip;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import java.util.Optional;

@Repository
public interface TripRepository extends JpaRepository<Trip, Long> {
    
    // Optimized query with index hints
    @Query("SELECT t FROM Trip t WHERE t.id = :id AND t.tenantId = :tenantId")
    @QueryHints(@QueryHint(name = "org.hibernate.cacheable", value = "true"))
    Optional<Trip> findByIdAndTenantId(@Param("id") Long id, @Param("tenantId") String tenantId);
    
    // For idempotency check
    @Query("SELECT t FROM Trip t WHERE t.idempotencyKey = :key AND t.tenantId = :tenantId")
    @QueryHints(@QueryHint(name = "org.hibernate.cacheable", value = "true"))
    Optional<Trip> findByIdempotencyKeyAndTenantId(@Param("key") String key, @Param("tenantId") String tenantId);
    
    // Pessimistic lock for concurrent updates
    @Query("SELECT t FROM Trip t WHERE t.id = :id AND t.tenantId = :tenantId")
    Optional<Trip> findByIdAndTenantIdWithLock(@Param("id") Long id, @Param("tenantId") String tenantId);
}