package com.kickedge.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Per-IP fixed-window limiter: a tight bucket for /api/auth (credential
 * stuffing) and a generous one for the rest of the API. In-memory, so run a
 * gateway-level limiter as well if you scale beyond one instance.
 */
public class RateLimitFilter extends OncePerRequestFilter {

    private static final class Window {
        final long minute;
        final AtomicInteger count = new AtomicInteger();

        Window(long minute) {
            this.minute = minute;
        }
    }

    private final int authPerMinute;
    private final int apiPerMinute;
    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();

    public RateLimitFilter(int authPerMinute, int apiPerMinute) {
        this.authPerMinute = authPerMinute;
        this.apiPerMinute = apiPerMinute;
    }

    /**
     * The API is only reachable through the nginx container, which appends the
     * real peer address to X-Forwarded-For. The right-most entry is therefore
     * the one our own proxy wrote and cannot be forged by the client.
     */
    private static String clientIp(HttpServletRequest request) {
        String xff = request.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isBlank()) {
            String[] parts = xff.split(",");
            String last = parts[parts.length - 1].trim();
            if (!last.isEmpty() && last.length() <= 64) {
                return last;
            }
        }
        return request.getRemoteAddr();
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String path = request.getRequestURI();
        if (!path.startsWith("/api/")) {
            chain.doFilter(request, response);
            return;
        }
        boolean auth = path.startsWith("/api/auth/");
        int limit = auth ? authPerMinute : apiPerMinute;
        String key = (auth ? "a:" : "b:") + clientIp(request);
        long minute = System.currentTimeMillis() / 60_000L;
        if (windows.size() > 50_000) {
            windows.clear();
        }
        Window w = windows.compute(key, (k, old) -> old == null || old.minute != minute ? new Window(minute) : old);
        if (w.count.incrementAndGet() > limit) {
            response.setStatus(429);
            response.setHeader("Retry-After", "60");
            response.setContentType("application/json");
            response.getWriter().write("{\"code\":\"RATE_LIMITED\",\"message\":\"Too many requests. Please slow down.\"}");
            return;
        }
        chain.doFilter(request, response);
    }
}
