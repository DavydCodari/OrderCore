package com.davyd.ordercore.payment;

import com.davyd.ordercore.order.Order;
import com.davyd.ordercore.order.OrderStatus;
import com.davyd.ordercore.payment.exception.PaymentNotFoundException;
import com.davyd.ordercore.security.principal.OrderCorePrincipal;
import com.davyd.ordercore.user.User;
import com.davyd.ordercore.user.UserRole;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PaymentLookupTest {
    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void customerLookupUsesOwnershipAndMapsPayment() {
        var repository = mock(PaymentRepository.class);
        var user = new User("Customer", "customer@example.com", UserRole.CUSTOMER);
        var payment = new Payment(new Order(user, OrderStatus.CREATED), new BigDecimal("12.50"),
                "EUR", PaymentStatus.PENDING);
        when(repository.findByIdAndOrder_Customer_Id(7L, 42L)).thenReturn(Optional.of(payment));
        var service = new PaymentService(repository);

        var response = service.getPayment(7, 42);

        assertEquals(new BigDecimal("12.50"), response.price());
        assertEquals("EUR", response.currency());
        assertEquals(PaymentStatus.PENDING, response.status());
        assertThrows(PaymentNotFoundException.class, () -> service.getPayment(7, 99));
        verify(repository, never()).findById(anyLong());
    }

    @Test
    void controllerUsesTheAuthenticatedPrincipalForEachRole() {
        var service = mock(PaymentService.class);
        var controller = new PaymentController(service);
        var customer = new OrderCorePrincipal(42, "customer@example.com", null, UserRole.CUSTOMER);
        var admin = new OrderCorePrincipal(99, "admin@example.com", null, UserRole.ADMIN);

        controller.getPayment(7L, customer);
        controller.getPayment(7L, admin);

        verify(service).getPayment(7, 42);
        verify(service).getPaymentForAdmin(7);
    }

    @Test
    void adminLookupRequiresAdminAuthorityAndReturnsNotFoundForMissingPayment() {
        try (var context = new AnnotationConfigApplicationContext(SecurityTestConfig.class)) {
            var repository = context.getBean(PaymentRepository.class);
            var service = context.getBean(PaymentService.class);
            var customer = new OrderCorePrincipal(42, "customer@example.com", null, UserRole.CUSTOMER);
            authenticate(customer);
            assertThrows(AccessDeniedException.class, () -> service.getPaymentForAdmin(7));
            verify(repository, never()).findById(anyLong());

            var admin = new OrderCorePrincipal(99, "admin@example.com", null, UserRole.ADMIN);
            authenticate(admin);
            var payment = new Payment(new Order(new User("Customer", "customer@example.com", UserRole.CUSTOMER),
                    OrderStatus.CREATED), BigDecimal.ONE, "EUR", PaymentStatus.COMPLETED);
            when(repository.findById(7L)).thenReturn(Optional.of(payment));
            assertEquals(PaymentStatus.COMPLETED, service.getPaymentForAdmin(7).status());
            assertThrows(PaymentNotFoundException.class, () -> service.getPaymentForAdmin(8));
        }
    }

    private void authenticate(OrderCorePrincipal principal) {
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(principal, null, principal.getAuthorities()));
    }

    @Configuration
    @EnableMethodSecurity
    static class SecurityTestConfig {
        @Bean PaymentRepository paymentRepository() { return mock(PaymentRepository.class); }
        @Bean PaymentService paymentService(PaymentRepository repository) { return new PaymentService(repository); }
    }
}
