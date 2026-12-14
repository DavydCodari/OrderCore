package com.davyd.ordercore.order;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;

@Component
class OrderReservationCleanup {
    private static final Logger log = LoggerFactory.getLogger(OrderReservationCleanup.class);
    private static final int BATCH_SIZE = 100;

    private final OrderRepository orders;
    private final OrderService orderService;

    OrderReservationCleanup(OrderRepository orders, OrderService orderService) {
        this.orders = orders;
        this.orderService = orderService;
    }

    @Scheduled(fixedDelay = 60_000, initialDelay = 60_000)
    void releaseExpiredReservations() {
        var orderIds = orders.findExpiredReservationIds(OrderStatus.CREATED, Instant.now(),
                PageRequest.of(0, BATCH_SIZE));
        for (long orderId : orderIds) {
            try {
                orderService.expireReservation(orderId);
            } catch (RuntimeException exception) {
                log.warn("Could not release reservation for order {}", orderId, exception);
            }
        }
    }
}
