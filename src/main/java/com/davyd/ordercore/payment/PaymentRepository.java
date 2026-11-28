package com.davyd.ordercore.payment;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Long> {
    Optional<Payment> findByIdAndOrder_Customer_Id(Long id, Long customerId);

    Page<Payment> findByOrder_Customer_Id(Long customerId, Pageable pageable);

    Page<Payment> findByOrder_Customer_IdAndStatus(Long customerId, PaymentStatus status, Pageable pageable);

    Page<Payment> findByStatus(PaymentStatus status, Pageable pageable);
}
