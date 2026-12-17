package com.banking.security;

import com.banking.exception.ApiError;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfigurationSource;
import tools.jackson.databind.ObjectMapper;

@Configuration
class SecurityConfig {
    @Bean
    PasswordEncoder passwords() {
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    SecurityFilterChain security(HttpSecurity http, CorsConfigurationSource apiCors,
                                 ObjectMapper mapper,
                                 @Value("${app.railway-edge:false}") boolean railwayEdge) throws Exception {
        AuthenticationEntryPoint unauthorized = (request, response, error) ->
                reject(mapper, request, response, 401);
        return http
                .cors(cors -> cors.configurationSource(apiCors))
                .addFilterBefore(new AuthRateLimitFilter(mapper, System::nanoTime, 4096, railwayEdge),
                        org.springframework.security.web.access.intercept.AuthorizationFilter.class)
                .csrf(csrf -> csrf.ignoringRequestMatchers("/api/**"))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/health", "/swagger-ui/**", "/swagger-ui.html",
                                "/v3/api-docs", "/v3/api-docs/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/auth/register", "/api/v1/auth/login").permitAll()
                        .requestMatchers("/api/**").authenticated()
                        .anyRequest().denyAll())
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint((req, res, ex) ->
                                reject(mapper, req, res, req.getRequestURI().startsWith("/api/") ? 401 : 403))
                        .accessDeniedHandler((req, res, ex) -> reject(mapper, req, res, 403)))
                .oauth2ResourceServer(oauth -> oauth
                        .authenticationEntryPoint(unauthorized)
                        .jwt(jwt -> {}))
                .build();
    }

    private static void reject(ObjectMapper mapper, HttpServletRequest request,
                               HttpServletResponse response, int status) throws IOException {
        boolean unauthorized = status == 401;
        if (unauthorized) {
            response.setHeader("WWW-Authenticate", "Bearer");
        }
        response.setStatus(status);
        response.setContentType("application/json");
        mapper.writeValue(response.getOutputStream(), ApiError.of(status,
                unauthorized ? "UNAUTHORIZED" : "ACCESS_DENIED",
                unauthorized ? "Authentication required." : "Access denied.", request.getRequestURI()));
    }
}
