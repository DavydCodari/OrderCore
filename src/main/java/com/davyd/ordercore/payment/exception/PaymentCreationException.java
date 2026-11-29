package com.davyd.ordercore.payment.exception;

public class PaymentCreationException extends RuntimeException {
    public PaymentCreationException() {
        super("Payment can only be created for an unpaid order with items");
    }
}
