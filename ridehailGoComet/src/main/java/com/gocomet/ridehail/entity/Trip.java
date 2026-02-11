package com.gocomet.ridehail.entity;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Data
@Table(name = "trips", indexes = {
    @Index(name = "idx_tenant_status", columnList = "tenantId,status"),
    @Index(name = "idx_rider_tenant", columnList = "riderId,tenantId"),
    @Index(name = "idx_driver_tenant", columnList = "driverId,tenantId"),
    @Index(name = "idx_created_at", columnList = "createdAt"),
    @Index(name = "idx_idempotency", columnList = "idempotencyKey", unique = true)
})
public class Trip {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @Column(nullable = false, length = 50)
    private String tenantId;
    
    @Column(nullable = false)
    private Long riderId;
    
    private Long driverId;
    
    @Column(nullable = false, length = 20)
    @Enumerated(EnumType.STRING)
    private TripStatus status;
    
    @Column(nullable = false)
    private Double pickupLat;
    
    @Column(nullable = false)
    private Double pickupLng;
    
    private Double dropoffLat;
    private Double dropoffLng;
    
    private Double fare;
    private Double surgePricing = 1.0;
    
    @Column(length = 20)
    private String tier; // ECONOMY, PREMIUM, LUXURY
    
    @Column(length = 50)
    private String paymentMethod;
    
    @Column(unique = true, length = 100)
    private String idempotencyKey;
    
    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;
    
    @UpdateTimestamp
    private LocalDateTime updatedAt;
    
    private LocalDateTime assignedAt;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;
    
    @Version
    private Long version; // Optimistic locking for concurrency control
    
    public enum TripStatus {
        REQUESTED,
        SEARCHING,
        ASSIGNED,
        DRIVER_ARRIVED,
        IN_PROGRESS,
        PAUSED,
        COMPLETED,
        CANCELLED,
        PAYMENT_PENDING,
        PAYMENT_COMPLETED
    }
}