package com.swapnil.portfolioai.operations;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Clock;

@Component
@ConditionalOnProperty(name = "AI_RATE_LIMIT_ENABLED", havingValue = "true", matchIfMissing = true)
public class ApiRateLimitFilter extends OncePerRequestFilter {
    private final MinuteBudget budget;

    @org.springframework.beans.factory.annotation.Autowired
    public ApiRateLimitFilter(@Value("${AI_REQUESTS_PER_MINUTE:30}") int limit) {
        this(new MinuteBudget(Clock.systemUTC(), limit, 10000));
    }

    ApiRateLimitFilter(MinuteBudget budget) {
        this.budget = budget;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        // All current POST routes create sessions or generate answers.
        // Avoid matching raw URLs, which can have multiple equivalent encodings.
        return !"POST".equalsIgnoreCase(request.getMethod());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
            FilterChain chain) throws ServletException, IOException {
        int retryAfter = budget.tryAcquire(request.getRemoteAddr());
        if (retryAfter == 0) {
            chain.doFilter(request, response);
            return;
        }
        response.setStatus(429);
        response.setHeader("Retry-After", Integer.toString(retryAfter));
        response.setHeader("Cache-Control", "no-store");
        response.setContentType("application/json");
        response.getWriter().write("{\"error\":\"Too many requests. Please try again later.\"}");
    }
}
