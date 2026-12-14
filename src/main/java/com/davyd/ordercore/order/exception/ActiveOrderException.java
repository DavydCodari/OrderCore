package com.davyd.ordercore.order.exception;

public class ActiveOrderException extends RuntimeException {
    public ActiveOrderException() {
        super("You already have an unpaid order. Pay for it, cancel it, or wait for the reservation to expire.");
    }
}
