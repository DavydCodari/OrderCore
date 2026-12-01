package com.davyd.ordercore.user;

import com.davyd.ordercore.security.principal.OrderCorePrincipal;
import com.davyd.ordercore.common.exception.dto.ErrorResponse;
import com.davyd.ordercore.user.dto.request.ChangeEmailRequest;
import com.davyd.ordercore.user.dto.request.ChangeNameRequest;
import com.davyd.ordercore.user.dto.request.ChangePasswordRequest;
import com.davyd.ordercore.user.dto.request.DeleteAccountRequest;
import com.davyd.ordercore.user.dto.response.UserResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import com.davyd.ordercore.auth.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "User", description = "Manage the authenticated user account")
@RestController
@RequestMapping("/user")
@PreAuthorize("isAuthenticated()")
public class UserController {
    private final UserService userService;
    private final AuthService authService;

    public UserController(UserService userService, AuthService authService) {
        this.userService = userService;
        this.authService = authService;
    }

    @Operation(
            summary = "Close the current account",
            description = "Requires an authenticated session, a valid CSRF token, and the current password. " +
                    "Deletes the login credentials and shopping cart with its items, then invalidates the current session. " +
                    "The user record, orders, and payments are retained.",
            responses = {
                    @ApiResponse(responseCode = "204", description = "Account closed and session ended", content = @Content),
                    @ApiResponse(responseCode = "400", description = "Invalid request data", content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
                    @ApiResponse(responseCode = "401", description = "Authentication required or current password is incorrect"),
                    @ApiResponse(responseCode = "403", description = "Missing or invalid CSRF token", content = @Content),
                    @ApiResponse(responseCode = "409", description = "Account closure conflicts with existing data or a concurrent operation", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
            })
    @DeleteMapping("/me")
    public ResponseEntity<Void> deleteAccount(
            @Parameter(hidden = true) @AuthenticationPrincipal OrderCorePrincipal principal,
            @Valid @RequestBody DeleteAccountRequest body,
            HttpServletRequest request, HttpServletResponse response) {
        authService.deleteCredentials(principal.getUserId(), body.currentPassword());
        new SecurityContextLogoutHandler().logout(request, response,
                SecurityContextHolder.getContext().getAuthentication());
        return ResponseEntity.noContent().build();
    }

    @Operation(
            summary = "Change the current user's name",
            description = "Updates the authenticated user's name and returns the updated user. " +
                    "Requires an authenticated session and a valid CSRF token. The name must be nonblank and at most 100 characters.",
            responses = {
                    @ApiResponse(responseCode = "200", description = "Name updated", content = @Content(schema = @Schema(implementation = UserResponse.class))),
                    @ApiResponse(responseCode = "400", description = "Invalid request data", content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
                    @ApiResponse(responseCode = "401", description = "Authentication required", content = @Content),
                    @ApiResponse(responseCode = "403", description = "Missing or invalid CSRF token", content = @Content),
                    @ApiResponse(responseCode = "404", description = "User no longer exists", content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
                    @ApiResponse(responseCode = "409", description = "Update conflicts with existing data or a concurrent operation", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
            })
    @PatchMapping("/me/name")
    public ResponseEntity<UserResponse> changeName(
            @Parameter(hidden = true) @AuthenticationPrincipal OrderCorePrincipal principal,
            @Valid @RequestBody ChangeNameRequest request
    ) {
        UserResponse userResponse = userService.changeUserName(principal.getUserId(), request.name());
        return ResponseEntity.ok(userResponse);
    }

    @Operation(
            summary = "Change the current user's email",
            description = "Updates the authenticated user's email and returns the updated user. " +
                    "Requires an authenticated session and a valid CSRF token. The email must be valid and unique; " +
                    "submitting the current email succeeds without changing it.",
            responses = {
                    @ApiResponse(responseCode = "200", description = "Email updated or unchanged", content = @Content(schema = @Schema(implementation = UserResponse.class))),
                    @ApiResponse(responseCode = "400", description = "Invalid request data", content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
                    @ApiResponse(responseCode = "401", description = "Authentication required", content = @Content),
                    @ApiResponse(responseCode = "403", description = "Missing or invalid CSRF token", content = @Content),
                    @ApiResponse(responseCode = "404", description = "User no longer exists", content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
                    @ApiResponse(responseCode = "409", description = "Email already exists or the update conflicts with a concurrent operation", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
            })
    @PatchMapping("/me/email")
    public ResponseEntity<UserResponse> changeEmail(
            @Parameter(hidden = true) @AuthenticationPrincipal OrderCorePrincipal principal,
            @Valid @RequestBody ChangeEmailRequest request
    ) {
        UserResponse userResponse = userService.changeUserEmail(principal.getUserId(), request.email());
        return ResponseEntity.ok(userResponse);
    }

    @Operation(
            summary = "Change the current user's password",
            description = "Verifies the current password, updates the password, and returns the user. " +
                    "Requires an authenticated session and a valid CSRF token. The new password must be nonblank " +
                    "and between 17 and 255 characters. The current session remains active.",
            responses = {
                    @ApiResponse(responseCode = "200", description = "Password updated", content = @Content(schema = @Schema(implementation = UserResponse.class))),
                    @ApiResponse(responseCode = "400", description = "Invalid request data", content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
                    @ApiResponse(responseCode = "401", description = "Authentication required or current password is incorrect"),
                    @ApiResponse(responseCode = "403", description = "Missing or invalid CSRF token", content = @Content),
                    @ApiResponse(responseCode = "404", description = "User credentials no longer exist", content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
                    @ApiResponse(responseCode = "409", description = "Update conflicts with existing data or a concurrent operation", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
            })
    @PatchMapping("/me/password")
    public ResponseEntity<UserResponse> changePassword(
            @Parameter(hidden = true) @AuthenticationPrincipal OrderCorePrincipal principal,
            @Valid @RequestBody ChangePasswordRequest request
    ) {
        UserResponse userResponse = userService.changePassword(
                principal.getUserId(), request.currentPassword(), request.newPassword());
        return ResponseEntity.ok(userResponse);
    }
}
