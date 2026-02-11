package com.gocomet.ridehail.payments;

import org.springframework.stereotype.Component;

@Component
public class PaymentGatewayClient {

    // Simulated external PSP
    public boolean charge(Double amount) {
        return Math.random() > 0.05; // ~95% success
    }
}
