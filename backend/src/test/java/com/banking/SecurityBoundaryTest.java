package com.banking;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class SecurityBoundaryTest extends MySqlIntegrationTest {
    @Autowired MockMvc mvc;

    @ParameterizedTest
    @CsvSource({"login,15", "register,10"})
    void forwardedAddressesCannotResetQuota(String endpoint, int limit) throws Exception {
        for (int i = 0; i <= limit; i++) {
            var result = mvc.perform(post("/api/v1/auth/" + endpoint)
                    .with(req -> { req.setRemoteAddr("192.0.2.1"); return req; })
                    .header("Forwarded", "for=192.0.2." + i)
                    .header("X-Forwarded-For", "192.0.2." + i)
                    .contentType("application/json").content("{}"));
            if (i < limit) {
                result.andExpect(status().isBadRequest());
            } else {
                result.andExpect(status().isTooManyRequests())
                        .andExpect(header().exists("Retry-After"))
                        .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                        .andExpect(header().string("X-Frame-Options", "DENY"))
                        .andExpect(jsonPath("$.code").value("TOO_MANY_REQUESTS"));
            }
        }
    }
}
