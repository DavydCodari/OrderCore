package com.davyd.ordercore.product;

import com.davyd.ordercore.product.dto.response.ProductResponse;
import com.davyd.ordercore.product.dto.request.CreateProductRequest;
import com.davyd.ordercore.product.dto.request.UpdateProductRequest;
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
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

@Tag(name = "Products", description = "Browse products and manage the product catalog. Prices are in USD.")
@RestController
@RequestMapping("/product")
public class ProductController {
    private final ProductService productService;

    public ProductController(ProductService productService){
        this.productService = productService;
    }

    @Operation(
            summary = "Create a product",
            description = "Creates a visible product and returns it with a Location header pointing to its public URL. " +
                    "Requires an administrator session and a valid CSRF token. The name is required and limited to 100 characters; " +
                    "the optional description is limited to 100 characters; price and stock quantity must be nonnegative. " +
                    "Price allows up to 10 integer digits and 2 decimal places.",
            responses = {
                    @ApiResponse(responseCode = "201", description = "Product created", content = @Content(schema = @Schema(implementation = ProductResponse.class))),
                    @ApiResponse(responseCode = "400", description = "Invalid product data", content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
                    @ApiResponse(responseCode = "401", description = "Authentication required", content = @Content),
                    @ApiResponse(responseCode = "403", description = "Administrator role required or CSRF token missing or invalid"),
                    @ApiResponse(responseCode = "409", description = "Creation conflicts with existing data or a concurrent operation", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
            })
    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ProductResponse> createProduct(@Valid @RequestBody CreateProductRequest request) {
        ProductResponse product = productService.createProduct(
                request.name(), request.description(), request.price(), request.stockQuantity());
        return ResponseEntity.created(URI.create("/product/" + product.id())).body(product);
    }

    @Operation(
            summary = "Get a visible product",
            description = "Returns a visible product by ID. This endpoint is public; hidden products are treated as not found.",
            responses = {
                    @ApiResponse(responseCode = "200", description = "Product retrieved", content = @Content(schema = @Schema(implementation = ProductResponse.class))),
                    @ApiResponse(responseCode = "404", description = "Product does not exist or is hidden", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
            })
    @GetMapping("/{id}")
    @PreAuthorize("permitAll()")
    public ResponseEntity<ProductResponse> getProduct(
            @Parameter(description = "Product ID", required = true) @PathVariable Long id
    ) {
        return ResponseEntity.ok(productService.getProduct(id));
    }

    @Operation(
            summary = "List visible products",
            description = "Returns a page of visible products. This endpoint is public. Page numbers are zero-based; " +
                    "supported sort fields are id, name, description, price, stockQuantity and createdAt. " +
                    "Sorting defaults to ascending id and uses ascending id as a tie-breaker when omitted.",
            responses = {
                    @ApiResponse(responseCode = "200", description = "Page of visible products retrieved"),
                    @ApiResponse(responseCode = "400", description = "Invalid pagination or sort parameters")
            })
    @GetMapping
    @PreAuthorize("permitAll()")
    public ResponseEntity<Page<ProductResponse>> getProducts(Pageable pageable) {
        return ResponseEntity.ok(productService.getProducts(pageable));
    }

    @Operation(
            summary = "List all products",
            description = "Returns a page of products, including hidden products. Requires an administrator session. " +
                    "Page numbers are zero-based. Supported sort fields are id, name, description, price, stockQuantity " +
                    "and createdAt. Sorting defaults to ascending id and uses ascending id as a tie-breaker when omitted.",
            responses = {
                    @ApiResponse(responseCode = "200", description = "Page of products retrieved"),
                    @ApiResponse(responseCode = "400", description = "Invalid pagination or sort parameters"),
                    @ApiResponse(responseCode = "401", description = "Authentication required", content = @Content),
                    @ApiResponse(responseCode = "403", description = "Administrator role required")
            })
    @GetMapping("/admin")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Page<ProductResponse>> getProductsForAdmin(Pageable pageable) {
        return ResponseEntity.ok(productService.getProductsForAdmin(pageable));
    }

    @Operation(
            summary = "Update a product",
            description = "Updates the supplied non-null fields and returns the product. Requires an administrator session " +
                    "and a valid CSRF token. Name and description are limited to 100 characters; a supplied name must be nonblank. " +
                    "Price and stock quantity must be nonnegative; price allows up to 10 integer digits and 2 decimal places. " +
                    "Set visible to control whether the product appears in public endpoints. Null or omitted fields remain unchanged.",
            responses = {
                    @ApiResponse(responseCode = "200", description = "Product updated", content = @Content(schema = @Schema(implementation = ProductResponse.class))),
                    @ApiResponse(responseCode = "400", description = "Invalid product data", content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
                    @ApiResponse(responseCode = "401", description = "Authentication required", content = @Content),
                    @ApiResponse(responseCode = "403", description = "Administrator role required or CSRF token missing or invalid"),
                    @ApiResponse(responseCode = "404", description = "Product does not exist", content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
                    @ApiResponse(responseCode = "409", description = "Update conflicts with existing data or a concurrent operation", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
            })
    @PatchMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ProductResponse> updateProduct(
            @Parameter(description = "Product ID", required = true) @PathVariable Long id, @Valid @RequestBody UpdateProductRequest request
    ) {
        return ResponseEntity.ok(productService.updateProduct(id, request.name(), request.description(),
                request.price(), request.stockQuantity(), request.visible()));
    }

    @Operation(
            summary = "Get a product as an administrator",
            description = "Returns a product by ID, including a hidden product. Requires an administrator session.",
            responses = {
                    @ApiResponse(responseCode = "200", description = "Product retrieved", content = @Content(schema = @Schema(implementation = ProductResponse.class))),
                    @ApiResponse(responseCode = "401", description = "Authentication required", content = @Content),
                    @ApiResponse(responseCode = "403", description = "Administrator role required"),
                    @ApiResponse(responseCode = "404", description = "Product does not exist", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
            })
    @GetMapping("/admin/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ProductResponse> getProductForAdmin(@Parameter(description = "Product ID", required = true) @PathVariable Long id) {
        return ResponseEntity.ok(productService.getProductForAdmin(id));
    }


}
