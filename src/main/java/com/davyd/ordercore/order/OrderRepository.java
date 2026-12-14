package com.davyd.ordercore.order;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface OrderRepository extends JpaRepository<Order, Long> {
    Page<Order> findByCustomer_Id(Long customerId, Pageable pageable);

    Page<Order> findByCustomer_IdAndStatus(Long customerId, OrderStatus status, Pageable pageable);

    Optional<Order> findByIdAndCustomer_Id(long id, long customerId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from Order o where o.id = :id and o.customer.id = :customerId")
    Optional<Order> findOwnedForUpdate(@Param("id") long id, @Param("customerId") long customerId);

    boolean existsByIdAndCustomer_Id(long id, long customerId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from Order o where o.id = :id")
    Optional<Order> findForUpdate(@Param("id") long id);

    boolean existsByCustomer_IdAndStatus(long customerId, OrderStatus status);

    @Query("select o.id from Order o where o.status = :status and o.expiresAt <= :now order by o.expiresAt, o.id")
    List<Long> findExpiredReservationIds(@Param("status") OrderStatus status, @Param("now") Instant now,
                                         Pageable pageable);

    @Modifying
    @Query("update Order o set o.status = :delivered where o.id = :id " +
            "and o.customer.id = :customerId and o.status = :processing")
    int confirmDelivery(@Param("id") long id, @Param("customerId") long customerId,
                        @Param("processing") OrderStatus processing, @Param("delivered") OrderStatus delivered);
}
