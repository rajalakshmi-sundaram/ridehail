package com.gocomet.ridehail.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class RideResponseDto {
    private Long id;
    private String status;
    private Long riderId;
    private Long driverId;
    private DriverInfoDto driver;
    private Double fare;
    private Double surgePricing;
    private String tier;
    private LocalDateTime createdAt;
    private LocalDateTime assignedAt;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;
}

@Data
@NoArgsConstructor
@AllArgsConstructor
class DriverInfoDto {
    private Long id;
    private String name;
    private String phone;
    private Double rating;
    private Double currentLat;
    private Double currentLng;
}