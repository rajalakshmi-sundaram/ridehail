package com.gocomet.ridehail.entity;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Data
@Table(name = "drivers", indexes = {
    @Index(name = "idx_tenant_status", columnList = "tenantId,status"),
    @Index(name = "idx_location_status", columnList = "currentLat,currentLng,status"),
    @Index(name = "idx_tenant_available", columnList = "tenantId,status,tier")
})
public class Driver {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @Column(nullable = false, length = 50)
    private String tenantId;
    
    @Column(nullable = false, length = 100)
    private String name;
    
    @Column(nullable = false, unique = true, length = 15)
    private String phone;
    
    @Column(nullable = false, length = 20)
    @Enumerated(EnumType.STRING)
    private DriverStatus status;
    
    @Column(nullable = false)
    private Double currentLat;
    
    @Column(nullable = false)
    private Double currentLng;
    
    @Column(length = 20)
    private String tier; // ECONOMY, PREMIUM, LUXURY
    
    private Double rating = 5.0;
    
    @UpdateTimestamp
    private LocalDateTime locationUpdatedAt;
    
    @Version
    private Long version;
    
    public enum DriverStatus {
        AVAILABLE,
        ASSIGNED,
        ON_TRIP,
        OFFLINE
    }
}