package com.gocomet.ridehail.payments;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payments, Long> {

    Optional<Payments> findByIdempotencyKey(String idempotencyKey);
}
