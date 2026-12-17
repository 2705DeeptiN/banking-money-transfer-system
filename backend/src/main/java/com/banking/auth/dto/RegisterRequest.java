package com.banking.auth.dto;

import jakarta.validation.constraints.*;
import io.swagger.v3.oas.annotations.media.Schema;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

public record RegisterRequest(
        @NotBlank @Size(min = 2, max = 100) String fullName,
        @NotBlank @Email @Size(max = 254) String email,
        @NotBlank @Size(min = 10, max = 72)
        @Schema(accessMode = Schema.AccessMode.WRITE_ONLY, format = "password") String password) {
    public RegisterRequest {
        fullName = fullName == null ? null : fullName.strip();
        email = normalize(email);
    }

    static String normalize(String email) {
        return email == null ? null : email.strip().toLowerCase(Locale.ROOT);
    }

    @AssertTrue(message = "Password must not exceed 72 UTF-8 bytes.")
    @Schema(hidden = true)
    public boolean isPasswordLengthValid() {
        return password == null || password.getBytes(StandardCharsets.UTF_8).length <= 72;
    }

    @Override public String toString() { return "RegisterRequest[redacted]"; }
}
