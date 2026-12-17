package com.banking;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AuthenticationTest extends MySqlIntegrationTest {
    private static final String ROOT = "/api/v1/auth/";
    private final String email = UUID.randomUUID() + "@example.com";
    private final String password = UUID.randomUUID().toString();

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired JdbcTemplate jdbc;
    @Autowired JwtEncoder encoder;
    @Autowired JwtDecoder decoder;
    @Autowired PasswordEncoder passwords;

    private ResultActions submit(String endpoint, Map<String, String> body) throws Exception {
        return mvc.perform(post(ROOT + endpoint).contentType("application/json")
                .content(mapper.writeValueAsBytes(body)));
    }

    private ResultActions register() throws Exception {
        return submit("register", Map.of("fullName", "  Test User  ", "email", " " + email.toUpperCase() + " ",
                "password", password));
    }

    @Test
    void registrationPersistsNormalizedProfileAndBcryptHash() throws Exception {
        register().andExpect(status().isCreated()).andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.fullName").value("Test User")).andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.password").doesNotExist()).andExpect(jsonPath("$.passwordHash").doesNotExist());
        var hash = jdbc.queryForObject("""
                SELECT password_hash FROM users WHERE email = ? AND created_at IS NOT NULL AND updated_at IS NOT NULL
                """, String.class, email);
        assertThat(hash != null && hash.startsWith("$2") && passwords.matches(password, hash)).isTrue();
    }

    @Test
    void duplicateEmailIsConflict() throws Exception {
        register().andExpect(status().isCreated());
        submit("register", Map.of("fullName", "Other User", "email", email, "password", password))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("EMAIL_ALREADY_EXISTS"));
    }

    @Test
    void concurrentRegistrationsCreateOneRow() throws Exception {
        var start = new CyclicBarrier(2);
        Callable<Integer> attempt = () -> {
            start.await();
            return register().andReturn().getResponse().getStatus();
        };
        try (var executor = Executors.newFixedThreadPool(2)) {
            var first = executor.submit(attempt);
            var second = executor.submit(attempt);
            assertThat(List.of(first.get(), second.get())).containsExactlyInAnyOrder(201, 409);
        }
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM users WHERE email = ?", Integer.class, email))
                .isEqualTo(1);
    }

    @Test
    void invalidInputsIncludeSafeFieldErrors() throws Exception {
        submit("register", Map.of("email", "invalid", "fullName", " ", "password", "short"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors.email").exists())
                .andExpect(jsonPath("$.fieldErrors.fullName").exists())
                .andExpect(jsonPath("$.fieldErrors.password").exists());
        submit("register", Map.of("email", email, "fullName", "Test User", "password", "é".repeat(37)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.password").exists());
        submit("login", Map.of()).andExpect(status().isBadRequest());
        mvc.perform(post(ROOT + "login").contentType("application/json").content("{"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void loginIssuesThirtyMinuteTokenAndResolvesCurrentUser() throws Exception {
        var registered = register().andExpect(status().isCreated()).andReturn().getResponse();
        String id = mapper.readTree(registered.getContentAsByteArray()).get("id").asString();
        var response = submit("login", Map.of("email", " " + email + " ", "password", password))
                .andExpect(status().isOk()).andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(1800)).andExpect(jsonPath("$.user.passwordHash").doesNotExist())
                .andReturn().getResponse();
        String token = mapper.readTree(response.getContentAsByteArray()).get("accessToken").asString();
        var jwt = decoder.decode(token);
        assertThat(jwt.getSubject()).isEqualTo(id);
        assertThat(jwt.getExpiresAt()).isEqualTo(jwt.getIssuedAt().plusSeconds(1800));
        mvc.perform(get(ROOT + "me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
        reject(token.substring(0, token.lastIndexOf('.') + 1) + "A".repeat(43));
    }

    @Test
    void unknownEmailAndWrongPasswordReturnSameError() throws Exception {
        register().andExpect(status().isCreated());
        for (String address : List.of(email, "unknown-" + email)) {
            submit("login", Map.of("email", address, "password", UUID.randomUUID().toString()))
                    .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"))
                    .andExpect(jsonPath("$.message").value("Invalid email or password."));
        }
    }

    private void reject(String token) throws Exception {
        mvc.perform(get(ROOT + "me").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void rejectsMissingAndMalformedTokens() throws Exception {
        mvc.perform(get(ROOT + "me")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        reject("malformed");
    }

    @ParameterizedTest
    @ValueSource(strings = {"expired", "issuer", "audience", "missing-expiry", "subject"})
    void rejectsInvalidSignedClaims(String fault) throws Exception {
        Instant now = Instant.now();
        var claims = JwtClaimsSet.builder().issuedAt(now.minusSeconds(2000))
                .subject(fault.equals("subject") ? "invalid" : "1")
                .issuer(fault.equals("issuer") ? "other" : "banking-api")
                .audience(List.of(fault.equals("audience") ? "other" : "banking-web"));
        if (!fault.equals("missing-expiry")) {
            claims.expiresAt(fault.equals("expired") ? now.minusSeconds(1) : now.plusSeconds(30));
        }
        var header = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = encoder.encode(JwtEncoderParameters.from(header, claims.build())).getTokenValue();
        org.junit.jupiter.api.Assertions.assertThrows(JwtException.class, () -> decoder.decode(token));
        reject(token);
    }
}
