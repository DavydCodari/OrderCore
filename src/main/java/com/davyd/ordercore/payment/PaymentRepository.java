package com.davyd.ordercore.payment;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Long> {
    Optional<Payment> findByIdAndOrder_Customer_Id(Long id, Long customerId);

    Page<Payment> findByOrder_Customer_Id(Long customerId, Pageable pageable);

    Page<Payment> findByOrder_Customer_IdAndStatus(Long customerId, PaymentStatus status, Pageable pageable);

    Page<Payment> findByStatus(PaymentStatus status, Pageable pageable);

    boolean existsByIdAndOrder_Customer_Id(Long id, Long customerId);

    @Modifying
    @Query("update Payment p set p.status = :cancelled, p.version = p.version + 1 " +
            "where p.id = :id and p.order.customer.id = :customerId and p.status = :pending")
    int cancelPendingPayment(@Param("id") long id, @Param("customerId") long customerId,
                             @Param("pending") PaymentStatus pending, @Param("cancelled") PaymentStatus cancelled);
}
