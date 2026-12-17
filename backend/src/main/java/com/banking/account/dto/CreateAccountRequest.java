package com.banking.account.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.ValueDeserializer;
import tools.jackson.databind.annotation.JsonDeserialize;

public record CreateAccountRequest(
        @NotBlank @Size(max = 60) @Schema(example = "Savings") String accountName,
        @NotBlank @Pattern(regexp = "[0-9]{1,17}(\\.[0-9]{1,2})?",
                message = "Enter a non-negative amount with up to 17 integer digits and two decimal places.")
        @Schema(type = "string", example = "1250.50")
        @JsonDeserialize(using = DecimalText.class) String initialBalance) {

    public CreateAccountRequest {
        accountName = accountName == null ? null : accountName.strip();
    }

    // Reject JSON numbers before coercion loses the original scale or exponent.
    public static class DecimalText extends ValueDeserializer<String> {
        @Override
        public String deserialize(JsonParser parser, DeserializationContext context) {
            if (!parser.hasToken(JsonToken.VALUE_STRING)) {
                return context.reportInputMismatch(String.class, "Expected a decimal string");
            }
            return parser.getString();
        }
    }
}
