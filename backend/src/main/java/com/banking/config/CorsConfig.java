package com.banking.config;

import java.net.URI;
import java.util.List;
import org.springframework.core.env.Environment;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Configuration
class CorsConfig {
    @Bean
    UrlBasedCorsConfigurationSource apiCors(@Value("${app.cors.origins}") List<String> origins,
                                             Environment environment) {
        if (origins.isEmpty() || origins.stream().anyMatch(s -> s.isBlank() || s.contains("*"))) {
            throw new IllegalArgumentException("Explicit CORS origins required");
        }
        for (String origin : origins) {
            URI uri = URI.create(origin);
            boolean https = "https".equals(uri.getScheme());
            if (uri.getHost() == null || uri.getUserInfo() != null || !uri.getPath().isEmpty()
                    || uri.getQuery() != null || uri.getFragment() != null || uri.getPort() > 65535
                    || (!https && (environment.matchesProfiles("prod") || !"http".equals(uri.getScheme())))) {
                throw new IllegalArgumentException("Invalid CORS origin");
            }
        }
        var config = new CorsConfiguration();
        config.setExposedHeaders(List.of("Retry-After"));
        config.setAllowedOrigins(origins);
        config.setAllowedMethods(List.of("GET", "POST"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type", "Idempotency-Key"));
        var source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", config);
        return source;
    }
}
