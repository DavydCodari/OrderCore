package com.davyd.ordercore.payment.exception;

public class PaymentCreationException extends RuntimeException {
    public PaymentCreationException() {
        super("Payment requires an unpaid order with items and an active stock reservation");
    }
}
