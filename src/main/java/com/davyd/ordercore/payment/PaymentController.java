package com.davyd.ordercore.payment;

import com.davyd.ordercore.order.OrderService;
import com.davyd.ordercore.payment.dto.request.CreatePaymentRequest;
import com.davyd.ordercore.payment.dto.response.PaymentResponse;
import com.davyd.ordercore.security.principal.OrderCorePrincipal;
import com.davyd.ordercore.user.UserRole;
import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.net.URI;

@RestController
@RequestMapping("/payments")
@PreAuthorize("isAuthenticated()")
public class PaymentController {
    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping
    public ResponseEntity<PaymentResponse> create(@PathVariable long orderId,
                                                  @Parameter(hidden = true) @AuthenticationPrincipal OrderCorePrincipal principal,
                                                  @Valid @RequestBody CreatePaymentRequest request) {
        var payment = paymentService.create(orderId, principal.getUserId(), request.amount(), request.currency());
        return ResponseEntity.created(URI.create("/payments/" + payment.id())).body(payment);
    }

    @GetMapping
    public ResponseEntity<Page<PaymentResponse>> getPayments(
            @Parameter(hidden = true) @AuthenticationPrincipal OrderCorePrincipal principal,
            @RequestParam(required = false) PaymentStatus status,
            Pageable pageable) {
        Page<PaymentResponse> payments = principal.getRole() == UserRole.ADMIN
                ? paymentService.getPaymentsForAdmin(status, pageable)
                : paymentService.getPayments(principal.getUserId(), status, pageable);
        return ResponseEntity.ok(payments);
    }

    @GetMapping("/{id}")
    public ResponseEntity<PaymentResponse> getPayment(
            @PathVariable Long id,
            @Parameter(hidden = true) @AuthenticationPrincipal OrderCorePrincipal principal) {
        PaymentResponse payment = principal.getRole() == UserRole.ADMIN
                ? paymentService.getPaymentForAdmin(id)
                : paymentService.getPayment(id, principal.getUserId());
        return ResponseEntity.ok(payment);
    }

    @PatchMapping("/{id}/cancel")
    public ResponseEntity<Void> cancelPayment(
            @PathVariable Long id,
            @Parameter(hidden = true) @AuthenticationPrincipal OrderCorePrincipal principal) {
        paymentService.cancelPayment(id, principal.getUserId());
        return ResponseEntity.noContent().build();
    }
}
