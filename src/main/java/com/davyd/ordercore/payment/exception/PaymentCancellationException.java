package com.davyd.ordercore.payment.exception;

public class PaymentCancellationException extends RuntimeException {
    public PaymentCancellationException() {
        super("Only pending payments can be cancelled");
    }
}
