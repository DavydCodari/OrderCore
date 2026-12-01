package com.davyd.ordercore.cart;

import com.davyd.ordercore.cart.dto.response.ShoppingCartResponse;
import com.davyd.ordercore.cart.dto.request.AddCartItemRequest;
import com.davyd.ordercore.cart.dto.request.UpdateCartItemQuantityRequest;
import com.davyd.ordercore.cart.dto.response.CartItemResponse;
import com.davyd.ordercore.security.principal.OrderCorePrincipal;
import com.davyd.ordercore.common.exception.dto.ErrorResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Shopping cart", description = "Manage the authenticated user's shopping cart")
@RestController
@RequestMapping("/cart")
@PreAuthorize("isAuthenticated()")
public class ShoppingCartController {
    private final ShoppingCartService shoppingCartService;

    public ShoppingCartController(ShoppingCartService shoppingCartService){
        this.shoppingCartService = shoppingCartService;
    }

    @Operation(
            summary = "Get the current shopping cart",
            description = "Returns the authenticated user's cart and its items, ordered by item ID. " +
                    "Items indicate whether their products are currently visible.",
            responses = {
                    @ApiResponse(responseCode = "200", description = "Shopping cart retrieved", content = @Content(schema = @Schema(implementation = ShoppingCartResponse.class))),
                    @ApiResponse(responseCode = "401", description = "Authentication required", content = @Content),
                    @ApiResponse(responseCode = "404", description = "Shopping cart does not exist", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
            })
    @GetMapping
    public ResponseEntity<ShoppingCartResponse> getShoppingCart(
            @Parameter(hidden = true) @AuthenticationPrincipal OrderCorePrincipal principal){
        return ResponseEntity.ok(shoppingCartService.getShoppingCart(principal.getUserId()));
    }

    @Operation(
            summary = "Add an item to the shopping cart",
            description = "Adds a visible product to the authenticated user's cart and returns the new item. " +
                    "Product ID and quantity must be positive. A product can appear only once in the cart; " +
                    "use the quantity update endpoint for an existing item. Requires a valid CSRF token.",
            responses = {
                    @ApiResponse(responseCode = "201", description = "Cart item created", content = @Content(schema = @Schema(implementation = CartItemResponse.class))),
                    @ApiResponse(responseCode = "400", description = "Invalid product ID or quantity", content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
                    @ApiResponse(responseCode = "401", description = "Authentication required", content = @Content),
                    @ApiResponse(responseCode = "403", description = "Missing or invalid CSRF token", content = @Content),
                    @ApiResponse(responseCode = "404", description = "Cart or visible product does not exist", content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
                    @ApiResponse(responseCode = "409", description = "Product is already in the cart or the request conflicts with existing data or a concurrent operation", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
            })
    @PostMapping("/items")
    public ResponseEntity<CartItemResponse> addCartItem(
            @Parameter(hidden = true) @AuthenticationPrincipal OrderCorePrincipal principal,
            @Valid @RequestBody AddCartItemRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(
                shoppingCartService.addCartItem(principal.getUserId(), request.productId(), request.quantity()));
    }

    @Operation(
            summary = "Update a cart item's quantity",
            description = "Replaces the quantity of an item in the authenticated user's cart and returns the updated item. " +
                    "The quantity must be positive. Requires a valid CSRF token.",
            responses = {
                    @ApiResponse(responseCode = "200", description = "Cart item updated", content = @Content(schema = @Schema(implementation = CartItemResponse.class))),
                    @ApiResponse(responseCode = "400", description = "Invalid quantity", content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
                    @ApiResponse(responseCode = "401", description = "Authentication required", content = @Content),
                    @ApiResponse(responseCode = "403", description = "Missing or invalid CSRF token", content = @Content),
                    @ApiResponse(responseCode = "404", description = "Cart or item in the current user's cart does not exist", content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
                    @ApiResponse(responseCode = "409", description = "Update conflicts with existing data or a concurrent operation", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
            })
    @PatchMapping("/items/{itemId}")
    public ResponseEntity<CartItemResponse> updateCartItemQuantity(
            @Parameter(hidden = true) @AuthenticationPrincipal OrderCorePrincipal principal,
            @Parameter(description = "Cart item ID", required = true) @PathVariable Long itemId, @Valid @RequestBody UpdateCartItemQuantityRequest request) {
        return ResponseEntity.ok(shoppingCartService.updateCartItemQuantity(
                principal.getUserId(), itemId, request.quantity()));
    }

    @Operation(
            summary = "Remove an item from the shopping cart",
            description = "Removes the specified item from the authenticated user's cart. Requires a valid CSRF token.",
            responses = {
                    @ApiResponse(responseCode = "204", description = "Cart item removed", content = @Content),
                    @ApiResponse(responseCode = "401", description = "Authentication required", content = @Content),
                    @ApiResponse(responseCode = "403", description = "Missing or invalid CSRF token", content = @Content),
                    @ApiResponse(responseCode = "404", description = "Cart or item in the current user's cart does not exist", content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
                    @ApiResponse(responseCode = "409", description = "Removal conflicts with existing data or a concurrent operation", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
            })
    @DeleteMapping("/items/{itemId}")
    public ResponseEntity<Void> deleteCartItem(
            @Parameter(hidden = true) @AuthenticationPrincipal OrderCorePrincipal principal,
            @Parameter(description = "Cart item ID", required = true) @PathVariable Long itemId) {
        shoppingCartService.deleteCartItem(principal.getUserId(), itemId);
        return ResponseEntity.noContent().build();
    }

    @Operation(
            summary = "Clear the shopping cart",
            description = "Removes all items from the authenticated user's cart while keeping the cart. " +
                    "Succeeds if the cart is already empty. Requires a valid CSRF token.",
            responses = {
                    @ApiResponse(responseCode = "204", description = "Shopping cart cleared", content = @Content),
                    @ApiResponse(responseCode = "401", description = "Authentication required", content = @Content),
                    @ApiResponse(responseCode = "403", description = "Missing or invalid CSRF token", content = @Content),
                    @ApiResponse(responseCode = "404", description = "Shopping cart does not exist", content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
                    @ApiResponse(responseCode = "409", description = "Clearing the cart conflicts with existing data or a concurrent operation", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
            })
    @DeleteMapping("/items")
    public ResponseEntity<Void> clearCart(
            @Parameter(hidden = true) @AuthenticationPrincipal OrderCorePrincipal principal) {
        shoppingCartService.clearCart(principal.getUserId());
        return ResponseEntity.noContent().build();
    }
}
