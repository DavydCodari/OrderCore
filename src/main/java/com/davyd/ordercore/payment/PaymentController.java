package com.davyd.ordercore.payment;

import com.davyd.ordercore.payment.dto.request.CreatePaymentRequest;
import com.davyd.ordercore.payment.dto.response.PaymentResponse;
import com.davyd.ordercore.security.principal.OrderCorePrincipal;
import com.davyd.ordercore.user.UserRole;
import com.davyd.ordercore.common.exception.dto.ErrorResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.net.URI;

@Tag(name = "Payments", description = "Create, view and cancel payments")
@RestController
@PreAuthorize("isAuthenticated()")
public class PaymentController {
    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @Operation(
            summary = "Create a payment for an order",
            description = "Creates and immediately evaluates a payment for an order belonging to the authenticated user. " +
                    "The order must be in CREATED status, contain items, and be within its reservation deadline. " +
                    "A sufficient amount completes the payment and moves the order to PROCESSING. " +
                    "A lower amount produces a FAILED payment and keeps the original deadline. " +
                    "The amount is in USD and must be nonnegative with at most 10 integer digits and 2 decimal places. " +
                    "Requires a valid CSRF token. Returns the payment and its URL in the Location header.",
            responses = {
                    @ApiResponse(responseCode = "201", description = "Payment created and evaluated", content = @Content(schema = @Schema(implementation = PaymentResponse.class))),
                    @ApiResponse(responseCode = "400", description = "Invalid payment data", content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
                    @ApiResponse(responseCode = "401", description = "Authentication required", content = @Content),
                    @ApiResponse(responseCode = "403", description = "Missing or invalid CSRF token", content = @Content),
                    @ApiResponse(responseCode = "404", description = "Order does not exist in the current user's orders", content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
                    @ApiResponse(responseCode = "409", description = "Order cannot be paid, or the request conflicts with existing data or a concurrent operation", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
            })
    @PostMapping("/orders/{orderId}/payments")
    public ResponseEntity<PaymentResponse> createPayment(@Parameter(description = "Order ID", required = true) @PathVariable long orderId,
                                                  @Parameter(hidden = true) @AuthenticationPrincipal OrderCorePrincipal principal,
                                                  @Valid @RequestBody CreatePaymentRequest request) {
        var payment = paymentService.create(orderId, principal.getUserId(), request.amount());
        return ResponseEntity.created(URI.create("/payments/" + payment.id())).body(payment);
    }

    @Operation(
            summary = "List payments",
            description = "Returns a page of payments, optionally filtered by status. Administrators can view all payments; " +
                    "other users can view payments for their own orders. Page numbers are zero-based. Supported sort fields " +
                    "are id, price and createdAt; sorting defaults to id and uses id as a tie-breaker when omitted. Amounts are in USD.",
            responses = {
                    @ApiResponse(responseCode = "200", description = "Page of payments retrieved"),
                    @ApiResponse(responseCode = "400", description = "Invalid status, pagination or sort parameters"),
                    @ApiResponse(responseCode = "401", description = "Authentication required", content = @Content)
            })
    @GetMapping("/payments")
    public ResponseEntity<Page<PaymentResponse>> getPayments(
            @Parameter(hidden = true) @AuthenticationPrincipal OrderCorePrincipal principal,
            @Parameter(description = "Optional payment status filter") @RequestParam(required = false) PaymentStatus status,
            Pageable pageable) {
        Page<PaymentResponse> payments = principal.getRole() == UserRole.ADMIN
                ? paymentService.getPaymentsForAdmin(status, pageable)
                : paymentService.getPayments(principal.getUserId(), status, pageable);
        return ResponseEntity.ok(payments);
    }

    @Operation(
            summary = "Get a payment",
            description = "Returns a payment by ID. Administrators can view any payment; other users can view payments " +
                    "only for their own orders. The amount is in USD.",
            responses = {
                    @ApiResponse(responseCode = "200", description = "Payment retrieved", content = @Content(schema = @Schema(implementation = PaymentResponse.class))),
                    @ApiResponse(responseCode = "401", description = "Authentication required", content = @Content),
                    @ApiResponse(responseCode = "404", description = "Payment does not exist or is not accessible to the current user", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
            })
    @GetMapping("/payments/{id}")
    public ResponseEntity<PaymentResponse> getPayment(
            @Parameter(description = "Payment ID", required = true) @PathVariable Long id,
            @Parameter(hidden = true) @AuthenticationPrincipal OrderCorePrincipal principal) {
        PaymentResponse payment = principal.getRole() == UserRole.ADMIN
                ? paymentService.getPaymentForAdmin(id)
                : paymentService.getPayment(id, principal.getUserId());
        return ResponseEntity.ok(payment);
    }

    @Operation(
            summary = "Cancel a pending payment",
            description = "Changes a PENDING payment for the authenticated user's own order to CANCELLED. " +
                    "This ownership requirement also applies to administrators. Payment creation immediately finishes payments, " +
                    "so payments created by this API are normally already COMPLETED or FAILED. Requires a valid CSRF token.",
            responses = {
                    @ApiResponse(responseCode = "204", description = "Payment cancelled", content = @Content),
                    @ApiResponse(responseCode = "401", description = "Authentication required", content = @Content),
                    @ApiResponse(responseCode = "403", description = "Missing or invalid CSRF token", content = @Content),
                    @ApiResponse(responseCode = "404", description = "Payment does not exist for the current user's orders", content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
                    @ApiResponse(responseCode = "409", description = "Payment is not pending or the request conflicts with a concurrent operation", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
            })
    @PatchMapping("/payments/{id}/cancel")
    public ResponseEntity<Void> cancelPayment(
            @Parameter(description = "Payment ID", required = true) @PathVariable Long id,
            @Parameter(hidden = true) @AuthenticationPrincipal OrderCorePrincipal principal) {
        paymentService.cancelPayment(id, principal.getUserId());
        return ResponseEntity.noContent().build();
    }
}
