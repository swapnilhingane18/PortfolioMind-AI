package com.swapnil.portfolioai.config;

import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.CorsFilter;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 50)
public class WidgetCorsFilter extends CorsFilter {

    public WidgetCorsFilter(@Value("${WIDGET_ALLOWED_ORIGINS:}") String origins) {
        super(configure(origins));
    }

    private static UrlBasedCorsConfigurationSource configure(String origins) {
        var policy = new CorsConfiguration();
        policy.setAllowedOrigins(WidgetOrigins.parse(origins));
        policy.setAllowedMethods(List.of("GET", "POST", "DELETE"));
        policy.setAllowedHeaders(List.of("Content-Type", "X-Conversation-Token"));
        policy.setExposedHeaders(List.of("Retry-After"));
        policy.setAllowCredentials(false);
        policy.setMaxAge(600L);

        var source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/conversations", policy);
        source.registerCorsConfiguration("/api/conversations/**", policy);

        var branding = new CorsConfiguration();
        branding.setAllowedOrigins(policy.getAllowedOrigins());
        branding.setAllowedMethods(List.of("GET"));
        branding.setMaxAge(600L);
        source.registerCorsConfiguration("/api/widget/config", branding);
        return source;
    }
}
