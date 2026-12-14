package com.davyd.ordercore.security.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

final class AuthRateLimitFilter extends OncePerRequestFilter {
    private static final long WINDOW_NANOS = Duration.ofMinutes(1).toNanos();
    private static final int MAX_TRACKED_CLIENTS_AND_ENDPOINTS = 10_000;
    private static final List<Limit> LIMITS = List.of(
            new Limit(PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/auth/login"), 10),
            new Limit(PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/auth/register"), 5),
            new Limit(PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.GET, "/auth/csrf"), 30)
    );

    private final Map<ClientEndpoint, Window> windows = new HashMap<>();
    private long lastCleanup = System.nanoTime();

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        for (Limit limit : LIMITS) {
            if (limit.matcher().matches(request)) {
                long retryAfter = retryAfterSeconds(new ClientEndpoint(request.getRemoteAddr(), limit));
                if (retryAfter > 0) {
                    response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
                    response.setHeader(HttpHeaders.RETRY_AFTER, Long.toString(retryAfter));
                    response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
                    return;
                }
                break;
            }
        }
        chain.doFilter(request, response);
    }

    private synchronized long retryAfterSeconds(ClientEndpoint clientEndpoint) {
        long now = System.nanoTime();
        if (now - lastCleanup >= WINDOW_NANOS) {
            windows.values().removeIf(window -> now - window.startedAt() >= WINDOW_NANOS);
            lastCleanup = now;
        }

        Window window = windows.get(clientEndpoint);
        if (window == null && windows.size() >= MAX_TRACKED_CLIENTS_AND_ENDPOINTS) {
            return secondsRoundedUp(WINDOW_NANOS - (now - lastCleanup));
        }
        if (window == null || now - window.startedAt() >= WINDOW_NANOS) {
            windows.put(clientEndpoint, new Window(now, 1));
            return 0;
        }
        if (window.requests() >= clientEndpoint.limit().requests()) {
            return secondsRoundedUp(WINDOW_NANOS - (now - window.startedAt()));
        }
        windows.put(clientEndpoint, new Window(window.startedAt(), window.requests() + 1));
        return 0;
    }

    private static long secondsRoundedUp(long nanos) {
        return TimeUnit.NANOSECONDS.toSeconds(nanos - 1) + 1;
    }

    private record Limit(RequestMatcher matcher, int requests) {}

    private record ClientEndpoint(String address, Limit limit) {}

    private record Window(long startedAt, int requests) {}
}
