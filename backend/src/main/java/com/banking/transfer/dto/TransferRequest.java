package com.banking.transfer.dto;

import com.banking.common.StrictText;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.ValueDeserializer;
import tools.jackson.databind.annotation.JsonDeserialize;

public record TransferRequest(
        @NotNull @Positive @JsonDeserialize(using = IntegerId.class) Long sourceAccountId,
        @NotNull @Pattern(regexp = "[0-9]{12}") @Schema(example = "123456789012")
        @JsonDeserialize(using = StrictText.class) String destinationAccountNumber,
        @NotNull @Pattern(regexp = "[0-9]{1,17}(\\.[0-9]{1,2})?")
        @DecimalMin("0.01") @Schema(example = "500.00")
        @JsonDeserialize(using = StrictText.class) String amount,
        @Size(max = 255) @JsonDeserialize(using = StrictText.class) String description) {

    public BigDecimal value() {
        return new BigDecimal(amount).setScale(2);
    }

    public static class IntegerId extends ValueDeserializer<Long> {
        @Override
        public Long deserialize(JsonParser parser, DeserializationContext context) {
            if (!parser.hasToken(JsonToken.VALUE_NUMBER_INT)) {
                return context.reportInputMismatch(Long.class, "Expected an integer ID");
            }
            return parser.getLongValue();
        }
    }
}
