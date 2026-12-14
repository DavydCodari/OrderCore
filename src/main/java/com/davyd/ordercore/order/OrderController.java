package com.davyd.ordercore.order;

import com.davyd.ordercore.order.dto.response.OrderResponse;
import com.davyd.ordercore.security.principal.OrderCorePrincipal;
import com.davyd.ordercore.common.exception.dto.ErrorResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.net.URI;

@Tag(name = "Orders", description = "Create and manage the authenticated user's orders. Prices are in USD.")
@RestController
@RequestMapping("/orders")
@PreAuthorize("isAuthenticated()")
public class OrderController {
    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @Operation(
            summary = "Create an order from the shopping cart",
            description = "Creates a CREATED order from the cart at current prices, reserves stock for 15 minutes, and clears the cart. " +
                    "The response includes the payment deadline in expiresAt. Only one unpaid order per customer may hold stock. " +
                    "The cart must contain visible products with sufficient stock. Requires a valid CSRF token. " +
                    "Returns the order URL in the Location header.",
            responses = {
                    @ApiResponse(responseCode = "201", description = "Order created", content = @Content(schema = @Schema(implementation = OrderResponse.class))),
                    @ApiResponse(responseCode = "401", description = "Authentication required", content = @Content),
                    @ApiResponse(responseCode = "403", description = "Missing or invalid CSRF token", content = @Content),
                    @ApiResponse(responseCode = "404", description = "Shopping cart does not exist", content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
                    @ApiResponse(responseCode = "409", description = "An unpaid order already holds stock, the cart is empty, a product is unavailable or has insufficient stock, or the request conflicts with a concurrent operation or existing data", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
            })
    @PostMapping
    public ResponseEntity<OrderResponse> createOrder(
            @Parameter(hidden = true) @AuthenticationPrincipal OrderCorePrincipal principal) {
        OrderResponse order = orderService.createOrder(principal.getUserId());
        return ResponseEntity.created(URI.create("/orders/" + order.id())).body(order);
    }

    @Operation(
            summary = "Get an order",
            description = "Returns an order belonging to the authenticated user. Its items are ordered by item ID ascending.",
            responses = {
                    @ApiResponse(responseCode = "200", description = "Order retrieved", content = @Content(schema = @Schema(implementation = OrderResponse.class))),
                    @ApiResponse(responseCode = "401", description = "Authentication required", content = @Content),
                    @ApiResponse(responseCode = "404", description = "Order does not exist in the current user's orders", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
            })
    @GetMapping("/{id}")
    public ResponseEntity<OrderResponse> getOrder(
            @Parameter(hidden = true) @AuthenticationPrincipal OrderCorePrincipal principal,
            @Parameter(description = "Order ID", required = true) @PathVariable Long id) {
        return ResponseEntity.ok(orderService.getOrder(principal.getUserId(), id));
    }

    @Operation(
            summary = "List the current user's orders",
            description = "Returns a page of the authenticated user's orders, optionally filtered by status. " +
                    "Page numbers are zero-based. Supported sort fields are id, createdAt and status; sorting defaults " +
                    "to ascending id and uses ascending id as a tie-breaker when omitted. Each order's items are ordered by item ID ascending.",
            responses = {
                    @ApiResponse(responseCode = "200", description = "Page of orders retrieved"),
                    @ApiResponse(responseCode = "400", description = "Invalid status, pagination or sort parameters"),
                    @ApiResponse(responseCode = "401", description = "Authentication required", content = @Content)
            })
    @GetMapping
    public ResponseEntity<Page<OrderResponse>> getOrders(
            @Parameter(hidden = true) @AuthenticationPrincipal OrderCorePrincipal principal,
            @Parameter(description = "Optional order status filter") @RequestParam(required = false) OrderStatus orderStatus,
            Pageable pageable
    ) {
        return ResponseEntity.ok(orderService.getOrders(pageable, principal.getUserId(), orderStatus));
    }

    @Operation(
            summary = "Cancel an order",
            description = "Closes a CREATED order and releases its reserved stock. The order becomes CANCELLED " +
                    "before its deadline or EXPIRED after its deadline. Requires a valid CSRF token.",
            responses = {
                    @ApiResponse(responseCode = "204", description = "Order cancelled", content = @Content),
                    @ApiResponse(responseCode = "401", description = "Authentication required", content = @Content),
                    @ApiResponse(responseCode = "403", description = "Missing or invalid CSRF token", content = @Content),
                    @ApiResponse(responseCode = "404", description = "Order does not exist in the current user's orders", content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
                    @ApiResponse(responseCode = "409", description = "Order cannot be cancelled in its current state or the request conflicts with a concurrent operation", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
            })
    @PatchMapping("/{id}/cancel")
    public ResponseEntity<Void> cancelOrder(
            @Parameter(hidden = true) @AuthenticationPrincipal OrderCorePrincipal principal,
            @Parameter(description = "Order ID", required = true) @PathVariable Long id) {
        orderService.cancelOrder(principal.getUserId(), id);
        return ResponseEntity.noContent().build();
    }

    @Operation(
            summary = "Confirm order delivery",
            description = "Changes an order belonging to the authenticated user from PROCESSING to DELIVERED. " +
                    "Requires a valid CSRF token.",
            responses = {
                    @ApiResponse(responseCode = "204", description = "Delivery confirmed", content = @Content),
                    @ApiResponse(responseCode = "401", description = "Authentication required", content = @Content),
                    @ApiResponse(responseCode = "403", description = "Missing or invalid CSRF token", content = @Content),
                    @ApiResponse(responseCode = "404", description = "Order does not exist in the current user's orders", content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
                    @ApiResponse(responseCode = "409", description = "Delivery cannot be confirmed in the order's current state or the request conflicts with a concurrent operation", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
            })
    @PatchMapping("/{id}/deliver")
    public ResponseEntity<Void> confirmDelivery(
            @Parameter(hidden = true) @AuthenticationPrincipal OrderCorePrincipal principal,
            @Parameter(description = "Order ID", required = true) @PathVariable Long id) {
        orderService.confirmDelivery(principal.getUserId(), id);
        return ResponseEntity.noContent().build();
    }
}
