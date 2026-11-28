package com.davyd.ordercore.payment.dto.response;

import com.davyd.ordercore.payment.PaymentStatus;

import java.math.BigDecimal;
import java.time.Instant;

public record PaymentResponse(Long id, Long orderId, BigDecimal price, String currency,
                              PaymentStatus status, Instant createdAt) {
}
