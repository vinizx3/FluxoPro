package com.vftech.fluxopro.common.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class AuthRateLimitFilter extends OncePerRequestFilter {

    private record Rule(int maxRequests, Duration window) {
    }

    private record Window(Instant end, int count) {
    }

    private static final Map<String, Rule> RULES = Map.of(
            "/auth/login", new Rule(20, Duration.ofMinutes(1)),
            "/auth/register", new Rule(5, Duration.ofMinutes(10)),
            "/auth/forgot-password", new Rule(5, Duration.ofMinutes(15)),
            "/auth/reset-password", new Rule(10, Duration.ofMinutes(15)));

    private final Map<String, Window> windows = new ConcurrentHashMap<>();
    private final Clock clock;

    public AuthRateLimitFilter(Clock clock) {
        this.clock = clock;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !"POST".equals(request.getMethod()) || !RULES.containsKey(request.getRequestURI());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String path = request.getRequestURI();
        Rule rule = RULES.get(path);
        Instant now = clock.instant();

        Window window = windows.compute(path + "|" + request.getRemoteAddr(),
                (key, old) -> old == null || !now.isBefore(old.end())
                        ? new Window(now.plus(rule.window()), 1)
                        : new Window(old.end(), old.count() + 1));

        if (window.count() > rule.maxRequests()) {
            long retryAfter = Math.max(1, Duration.between(now, window.end()).toSeconds());
            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(retryAfter));
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.getWriter().write("{\"status\":429,\"error\":\"Too Many Requests\"}");
            return;
        }
        chain.doFilter(request, response);
    }

    @Scheduled(fixedDelay = 300_000)
    void evictExpiredWindows() {
        Instant now = clock.instant();
        windows.values().removeIf(window -> !now.isBefore(window.end()));
    }
}
