package com.gocomet.ridehail.payments;

import com.gocomet.ridehail.entity.Trip;
import com.gocomet.ridehail.repository.TripRepository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PaymentService {

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired
    private TripRepository tripRepository;

    @Autowired
    private PaymentGatewayClient gatewayClient;

    @Transactional
    public Payments processPayment(
            Long tripId,
            String tenantId,
            String idempotencyKey) {

        return paymentRepository.findByIdempotencyKey(idempotencyKey)
                .orElseGet(() -> executePayment(tripId, tenantId, idempotencyKey));
    }

    private Payments executePayment(
        Long tripId,
        String tenantId,
        String idempotencyKey) {

        Trip trip = tripRepository.findById(tripId)
                .orElseThrow(() -> new RuntimeException("Trip not found"));

        if (!trip.getTenantId().equals(tenantId)) {
            throw new RuntimeException("Access denied");
        }

        if (!"COMPLETED".equals(trip.getStatus())) {
            throw new RuntimeException("Trip not completed");
        }

        System.out.println("====================================");
        System.out.println(" PAYMENT REQUEST RECEIVED");
        System.out.println("Trip ID        : " + tripId);
        System.out.println("Tenant         : " + tenantId);
        System.out.println("Amount         : ₹" + trip.getFare());
        System.out.println("IdempotencyKey : " + idempotencyKey);
        System.out.println("====================================");

        Payments payment = new Payments();
        payment.setTripId(tripId);
        payment.setTenantId(tenantId);
        payment.setAmount(trip.getFare());
        payment.setIdempotencyKey(idempotencyKey);
        payment.setStatus("INITIATED");

        paymentRepository.save(payment);

        System.out.println("⏳ PAYMENT INITIATED → Calling Gateway");

        boolean success = gatewayClient.charge(trip.getFare());

        payment.setStatus(success ? "SUCCESS" : "FAILED");
        paymentRepository.save(payment);

        System.out.println(
                success ? "PAYMENT SUCCESSFUL" : " PAYMENT FAILED"
        );
        System.out.println("Final Status   : " + payment.getStatus());
        System.out.println("====================================");

        return payment;
    }

}
