package com.davyd.ordercore.payment;

import jakarta.persistence.*;
import com.davyd.ordercore.common.util.Validation;
import com.davyd.ordercore.order.Order;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "payments")
public class Payment {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false)
    private Order order;

    @Column(precision = 12, scale = 2, nullable = false)
    private BigDecimal price;

    @Enumerated(EnumType.STRING)
    @Column(length = 30, nullable = false)
    private PaymentStatus status;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Version
    @Column(nullable = false)
    private Long version;

    protected Payment() {
    }

    public Payment(Order order, BigDecimal price, PaymentStatus status) {
        Validation.validateNotNull(order, "Order");
        Validation.validateBigDecimal(price, "Price");
        Validation.validateNotNull(status, "Status");

        this.order = order;
        this.price = price;
        this.status = status;
    }

    public void finish(boolean successful) {
        if (status != PaymentStatus.PENDING) {
            throw new IllegalStateException("Only pending payments can be finished");
        }
        status = successful ? PaymentStatus.COMPLETED : PaymentStatus.FAILED;
    }

    public Long getId() {
        return id;
    }

    public Order getOrder() {
        return order;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public PaymentStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
