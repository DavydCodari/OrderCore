package com.davyd.ordercore.auth;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import com.davyd.ordercore.auth.dto.request.LoginRequest;
import com.davyd.ordercore.auth.dto.request.RegisterRequest;
import com.davyd.ordercore.common.exception.dto.ErrorResponse;
import com.davyd.ordercore.security.principal.OrderCorePrincipal;
import com.davyd.ordercore.user.UserService;
import com.davyd.ordercore.user.dto.response.UserResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.*;

@Tag(
        name = "Authentication",
        description = "Session-based authentication, registration and current user profile"
)
@RestController
@RequestMapping("/auth")
public class AuthController {
    private static final Logger log = LoggerFactory.getLogger(AuthController.class);
    private static final String RETRY_AFTER_DESCRIPTION = "Seconds to wait before retrying.";
    private final AuthService authService;
    private final AuthenticationManager authenticationManager;
    private final SessionAuthenticationStrategy sessionAuthenticationStrategy;
    private final SecurityContextRepository securityContextRepository;
    private final UserService userService;

    public AuthController(
            AuthService authService,
            AuthenticationManager authenticationManager,
            SessionAuthenticationStrategy sessionAuthenticationStrategy,
            SecurityContextRepository securityContextRepository,
            UserService userService
    ) {
        this.authService = authService;
        this.authenticationManager = authenticationManager;
        this.sessionAuthenticationStrategy = sessionAuthenticationStrategy;
        this.securityContextRepository = securityContextRepository;
        this.userService = userService;
    }

    @Operation(
            summary = "Get a CSRF token",
            description = "Returns a CSRF token and its header and parameter names. Keep the session cookie and send the token " +
                    "in the indicated header for state-changing requests. Fetch a new token after login or registration.",
            responses = {
                    @ApiResponse(responseCode = "200", description = "CSRF token retrieved", content = @Content(schema = @Schema(implementation = CsrfToken.class))),
                    @ApiResponse(responseCode = "429", description = "CSRF token request rate limit exceeded", content = @Content,
                            headers = @Header(name = "Retry-After", description = RETRY_AFTER_DESCRIPTION,
                                    schema = @Schema(type = "integer", minimum = "1")))
            })
    @GetMapping("/csrf")
    @PreAuthorize("permitAll()")
    public ResponseEntity<CsrfToken> csrf(@Parameter(hidden = true) CsrfToken csrfToken){
        return ResponseEntity.ok(csrfToken);
    }

    @Operation(
            summary = "Register an account",
            description = "Creates a user, login credentials, and a shopping cart, then authenticates the user in an HTTP session. " +
                    "Only anonymous clients may register. A valid CSRF token is required. The name must be nonblank and at most " +
                    "100 characters; the email must be valid and unique; the password must be nonblank and 17 to 255 characters. " +
                    "Keep the session cookie and fetch a new CSRF token after registration.",
            responses = {
                    @ApiResponse(responseCode = "201", description = "Account created and user authenticated", content = @Content(schema = @Schema(implementation = UserResponse.class))),
                    @ApiResponse(responseCode = "400", description = "Invalid registration data", content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
                    @ApiResponse(responseCode = "403", description = "Missing or invalid CSRF token, or client is already authenticated"),
                    @ApiResponse(responseCode = "409", description = "Email already exists or registration conflicts with existing data", content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
                    @ApiResponse(responseCode = "429", description = "Registration request rate limit exceeded", content = @Content,
                            headers = @Header(name = "Retry-After", description = RETRY_AFTER_DESCRIPTION,
                                    schema = @Schema(type = "integer", minimum = "1"))),
                    @ApiResponse(responseCode = "503", description = "Account created, but automatic login failed; log in separately", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
            })
    @PostMapping("/register")
    @PreAuthorize("isAnonymous()")
    public ResponseEntity<?> register(
            @RequestBody
            @Valid
            RegisterRequest registerRequest,
            HttpServletRequest request,
            HttpServletResponse response
    ){
        UserResponse userResponse = authService.register(registerRequest.name(), registerRequest.email(),
                registerRequest.password());

        try {
            authenticateAndSave(registerRequest.email(), registerRequest.password(), request, response);
        } catch (RuntimeException exception) {
            log.error("Automatic login after registration failed", exception);
            SecurityContextHolder.clearContext();
            var session = request.getSession(false);
            if (session != null) {
                session.invalidate();
            }
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(new ErrorResponse(
                    HttpStatus.SERVICE_UNAVAILABLE.value(), HttpStatus.SERVICE_UNAVAILABLE.getReasonPhrase(),
                    "Your account was created, but automatic login failed. Please log in.",
                    java.time.LocalDateTime.now()));
        }

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(userResponse);
    }

    @Operation(
            summary = "Log in",
            description = "Authenticates an anonymous client using email and password and saves authentication in an HTTP session. " +
                    "A valid CSRF token is required. Keep the session cookie and fetch a new CSRF token after successful login. " +
                    "Returns the authenticated user's profile.",
            responses = {
                    @ApiResponse(responseCode = "200", description = "User authenticated", content = @Content(schema = @Schema(implementation = UserResponse.class))),
                    @ApiResponse(responseCode = "400", description = "Invalid login request", content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
                    @ApiResponse(responseCode = "401", description = "Invalid email or password", content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
                    @ApiResponse(responseCode = "403", description = "Missing or invalid CSRF token, or client is already authenticated"),
                    @ApiResponse(responseCode = "404", description = "Authenticated user no longer exists", content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
                    @ApiResponse(responseCode = "429", description = "Login request rate limit exceeded", content = @Content,
                            headers = @Header(name = "Retry-After", description = RETRY_AFTER_DESCRIPTION,
                                    schema = @Schema(type = "integer", minimum = "1")))
            })
    @PostMapping("/login")
    @PreAuthorize("isAnonymous()")
    public ResponseEntity<UserResponse> login(
            @RequestBody
            @Valid
            LoginRequest loginRequest,
            HttpServletRequest request,
            HttpServletResponse response
    ){
        Authentication authentication = authenticateAndSave(
                loginRequest.email(), loginRequest.password(), request, response
        );
        return ResponseEntity.ok(userService.getUser(authentication.getName()));
    }

    @Operation(
            summary = "Get the current user",
            description = "Returns the profile of the user authenticated by the current HTTP session.",
            responses = {
                    @ApiResponse(responseCode = "200", description = "Current user retrieved", content = @Content(schema = @Schema(implementation = UserResponse.class))),
                    @ApiResponse(responseCode = "401", description = "Authentication required", content = @Content),
                    @ApiResponse(responseCode = "404", description = "User no longer exists", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
            })
    @GetMapping("/me")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<UserResponse> me(
            @Parameter(hidden = true) @AuthenticationPrincipal OrderCorePrincipal principal
    ) {
        return ResponseEntity.ok(userService.getUser(principal.getUserId()));
    }

    private Authentication authenticateAndSave(
            String email,
            String password,
            HttpServletRequest request,
            HttpServletResponse response
    ) {
        Authentication authentication = authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(
                        email,
                        password
                )
        );

        sessionAuthenticationStrategy.onAuthentication(
                authentication, request, response
        );

        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);

        securityContextRepository.saveContext(context, request, response);

        return authentication;
    }
}
