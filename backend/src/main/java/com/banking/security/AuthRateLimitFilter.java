package com.banking.security;

import com.banking.exception.ApiError;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;
import org.springframework.http.HttpMethod;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.ObjectMapper;

final class AuthRateLimitFilter extends OncePerRequestFilter {
    private static final long WINDOW = TimeUnit.MINUTES.toNanos(1);
    private final ObjectMapper mapper;
    private final LongSupplier clock;
    private final int capacity;
    private final boolean railwayEdge;
    private final Map<String, Integer> counts = new HashMap<>();
    private long start;
    private final PathPatternRequestMatcher login = PathPatternRequestMatcher.withDefaults()
            .matcher(HttpMethod.POST, "/api/v1/auth/login");
    private final PathPatternRequestMatcher register = PathPatternRequestMatcher.withDefaults()
            .matcher(HttpMethod.POST, "/api/v1/auth/register");

    AuthRateLimitFilter(ObjectMapper mapper, LongSupplier clock, int capacity, boolean railwayEdge) {
        this.railwayEdge = railwayEdge;
        this.mapper = mapper;
        this.clock = clock;
        this.capacity = capacity;
        this.start = clock.getAsLong();
    }

    // Enable only behind Railway public ingress, which sets X-Real-IP.
    // Missing or ambiguous metadata shares one fallback quota across edge peers.
    String clientKey(HttpServletRequest request) {
        if (!railwayEdge) {
            return request.getRemoteAddr();
        }
        var values = request.getHeaders("X-Real-IP");
        String address = values.hasMoreElements() ? values.nextElement() : "";
        if (values.hasMoreElements() || address.length() > 45
                || !address.matches("[0-9a-fA-F:.]+")
                || (!address.contains(":") && !address.matches("[0-9]{1,3}(\\.[0-9]{1,3}){3}"))) {
            return "unknown";
        }
        try {
            // Only numeric literals reach the parser, never hostnames.
            return java.net.InetAddress.getByName(address).getHostAddress();
        } catch (java.net.UnknownHostException invalid) {
            return "unknown";
        }
    }

    // Never evict an active counter to admit a new peer. Only accounting holds the lock.
    synchronized long retryAfter(String peer, boolean signingIn) {
        long now = clock.getAsLong();
        if (now - start >= WINDOW) {
            counts.clear();
            start = now;
        }
        String key = (signingIn ? "login:" : "register:") + peer;
        int used = counts.getOrDefault(key, 0);
        if (used >= (signingIn ? 15 : 10) || (used == 0 && counts.size() >= capacity)) {
            return 1 + TimeUnit.NANOSECONDS.toSeconds(WINDOW - (now - start) - 1);
        }
        counts.put(key, used + 1);
        return 0;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        boolean signingIn = login.matches(request);
        if (signingIn || register.matches(request)) {
            long delay = retryAfter(clientKey(request), signingIn);
            if (delay > 0) {
                response.setStatus(429);
                response.setHeader("Retry-After", Long.toString(delay));
                response.setContentType("application/json");
                mapper.writeValue(response.getOutputStream(), ApiError.of(429, "TOO_MANY_REQUESTS",
                        "Too many attempts. Try again later.", request.getRequestURI()));
                return;
            }
        }
        chain.doFilter(request, response);
    }
}
