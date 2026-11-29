package com.davyd.ordercore.payment;

import com.davyd.ordercore.order.OrderItemRepository;
import com.davyd.ordercore.order.OrderRepository;
import com.davyd.ordercore.order.OrderStatus;
import com.davyd.ordercore.order.exception.OrderNotFoundException;
import com.davyd.ordercore.payment.dto.response.PaymentResponse;
import com.davyd.ordercore.payment.exception.PaymentCreationException;
import com.davyd.ordercore.payment.exception.PaymentNotFoundException;
import com.davyd.ordercore.payment.exception.PaymentCancellationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Set;

@Service
@Transactional(readOnly = true)
public class PaymentService {
    private static final Set<String> SORT_FIELDS = Set.of("id", "price", "currency", "createdAt");
    private final PaymentRepository paymentRepository;
    private final OrderRepository orders;
    private final OrderItemRepository items;

    public PaymentService(PaymentRepository paymentRepository,
                          OrderRepository orderRepository,
                          OrderItemRepository orderItemRepository) {
        this.paymentRepository = paymentRepository;
        this.orders = orderRepository;
        this.items = orderItemRepository;
    }

    @Transactional
    public PaymentResponse create(long orderId, long customerId, BigDecimal amount, String currency) {
        var order = orders.findForPayment(orderId, customerId)
                .orElseThrow(() -> new OrderNotFoundException(orderId));
        if (order.getStatus() != OrderStatus.CREATED) {
            throw new PaymentCreationException();
        }
        var orderItems = items.findByOrder_IdOrderByIdAsc(orderId);
        if (orderItems.isEmpty()) {
            throw new PaymentCreationException();
        }
        BigDecimal total = orderItems.stream()
                .map(item -> item.getPrice().multiply(BigDecimal.valueOf(item.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        var payment = paymentRepository.save(new Payment(order, amount, currency, PaymentStatus.PENDING));
        boolean successful = amount.compareTo(total) >= 0;
        payment.finish(successful);
        if (successful) {
            order.startProcessing();
        }
        return new PaymentResponse(payment.getId(), order.getId(), payment.getPrice(),
                payment.getCurrency(), payment.getStatus(), payment.getCreatedAt());
    }

    public PaymentResponse getPayment(long id, long customerId) {
        return toResponse(paymentRepository.findByIdAndOrder_Customer_Id(id, customerId)
                .orElseThrow(() -> new PaymentNotFoundException(id)));
    }

    @Transactional
    public void cancelPayment(long id, long customerId) {
        int updated = paymentRepository.cancelPendingPayment(id, customerId,
                PaymentStatus.PENDING, PaymentStatus.CANCELLED);
        if (updated == 0) {
            if (!paymentRepository.existsByIdAndOrder_Customer_Id(id, customerId)) {
                throw new PaymentNotFoundException(id);
            }
            throw new PaymentCancellationException();
        }
    }

    @PreAuthorize("hasRole('ADMIN')")
    public PaymentResponse getPaymentForAdmin(long id) {
        return toResponse(paymentRepository.findById(id)
                .orElseThrow(() -> new PaymentNotFoundException(id)));
    }

    public Page<PaymentResponse> getPayments(long customerId, PaymentStatus status, Pageable pageable) {
        Pageable paymentPage = paymentPage(pageable);
        Page<Payment> payments = status == null
                ? paymentRepository.findByOrder_Customer_Id(customerId, paymentPage)
                : paymentRepository.findByOrder_Customer_IdAndStatus(customerId, status, paymentPage);
        return payments.map(this::toResponse);
    }

    @PreAuthorize("hasRole('ADMIN')")
    public Page<PaymentResponse> getPaymentsForAdmin(PaymentStatus status, Pageable pageable) {
        Pageable paymentPage = paymentPage(pageable);
        Page<Payment> payments = status == null
                ? paymentRepository.findAll(paymentPage)
                : paymentRepository.findByStatus(status, paymentPage);
        return payments.map(this::toResponse);
    }

    private Pageable paymentPage(Pageable pageable) {
        Sort sort = pageable.getSort();
        for (Sort.Order order : sort) {
            if (!SORT_FIELDS.contains(order.getProperty())) {
                throw new IllegalArgumentException("Unsupported payment sort field");
            }
        }
        if (sort.isUnsorted()) {
            sort = Sort.by("id");
        } else if (sort.getOrderFor("id") == null) {
            sort = sort.and(Sort.by("id"));
        }
        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), sort);
    }

    private PaymentResponse toResponse(Payment payment) {
        return new PaymentResponse(payment.getId(), payment.getOrder().getId(), payment.getPrice(),
                payment.getCurrency(), payment.getStatus(), payment.getCreatedAt());
    }
}
