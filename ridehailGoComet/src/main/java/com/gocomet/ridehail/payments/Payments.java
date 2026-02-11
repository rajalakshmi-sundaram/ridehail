package com.gocomet.ridehail.payments;

import jakarta.persistence.*;
import lombok.Data;

@Entity
@Data
public class Payments {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long tripId;
    private String tenantId;

    private Double amount;
    private String status;   // INITIATED, SUCCESS, FAILED

    @Column(unique = true)
    private String idempotencyKey;
}
