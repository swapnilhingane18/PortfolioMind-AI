package com.swapnil.portfolioai.owner;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.UrlPathHelper;

/** Reject unauthenticated uploads before Spring resolves multipart arguments. */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 70)
@ConditionalOnProperty(name = "resume.enabled", havingValue = "true")
final class OwnerAccess extends OncePerRequestFilter {
    private final byte[] secret;

    OwnerAccess(@Value("${RESUME_OWNER_TOKEN:}") String token) {
        if (!token.matches("[0-9a-f]{64}")) {
            throw new IllegalArgumentException("Configure a random 32-byte hex owner token");
        }
        secret = token.getBytes(StandardCharsets.UTF_8);
    }

    boolean authorized(String token) {
        return token != null && MessageDigest.isEqual(secret, token.getBytes(StandardCharsets.UTF_8));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
            FilterChain chain) throws ServletException, IOException {
        String path = UrlPathHelper.defaultInstance.getPathWithinApplication(request);
        String type = request.getContentType();
        // This installation's only upload is the owner import. Check every multipart
        // request, independent of path encoding or servlet path normalization.
        boolean upload = type != null && type.regionMatches(true, 0, "multipart/", 0, 10);
        if (upload || path.startsWith("/owner/")) {
            response.setHeader("Cache-Control", "no-store");
            boolean editor = !upload && path.equals("/owner/resume") && request.getMethod().equals("GET");
            var tokens = request.getHeaders("X-Owner-Token");
            if (!editor && (!tokens.hasMoreElements() || !authorized(tokens.nextElement()) || tokens.hasMoreElements())) {
                response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                response.setContentType("application/json");
                response.getWriter().write("{\"error\":\"A valid owner token is required.\"}");
                return;
            }
        }
        chain.doFilter(request, response);
    }
}
