package com.davyd.ordercore.order;

import jakarta.persistence.*;
import com.davyd.ordercore.common.util.Validation;
import com.davyd.ordercore.user.User;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;

@Entity
@Table(name = "orders")
public class Order {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false)
    private User customer;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "expires_at")
    private Instant expiresAt;

    @Enumerated(EnumType.STRING)
    @Column(length = 30, nullable = false)
    private OrderStatus status;

    protected Order() {
    }

    public Order(User customer, OrderStatus status) {
        Validation.validateNotNull(customer, "Customer");
        Validation.validateNotNull(status, "Order status");
        this.customer = customer;
        this.status = status;
    }

    static Order withReservation(User customer, Instant expiresAt) {
        Validation.validateNotNull(expiresAt, "Reservation deadline");
        Order order = new Order(customer, OrderStatus.CREATED);
        order.expiresAt = expiresAt;
        return order;
    }

    public boolean isPayableAt(Instant now) {
        return status == OrderStatus.CREATED && expiresAt != null && now.isBefore(expiresAt);
    }

    void closeReservation(Instant now) {
        if (status != OrderStatus.CREATED) {
            throw new IllegalStateException("Only created orders have an open reservation");
        }
        status = isPayableAt(now) ? OrderStatus.CANCELLED : OrderStatus.EXPIRED;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public void startProcessing() {
        if (status != OrderStatus.CREATED) {
            throw new IllegalStateException("Only created orders can be processed");
        }
        status = OrderStatus.PROCESSING;
    }

    public Long getId() {
        return id;
    }

    public User getCustomer() {
        return customer;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public OrderStatus getStatus() {
        return status;
    }
}
