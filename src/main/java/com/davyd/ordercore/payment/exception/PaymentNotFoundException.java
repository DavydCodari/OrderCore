package com.davyd.ordercore.payment.exception;

import com.davyd.ordercore.common.exception.NotFoundException;

public class PaymentNotFoundException extends NotFoundException {
    public PaymentNotFoundException(long id) {
        super("Payment under ID " + id + " not found");
    }
}
