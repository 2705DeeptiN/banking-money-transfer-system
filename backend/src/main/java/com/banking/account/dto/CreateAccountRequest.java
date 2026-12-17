package com.banking.account.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import com.banking.common.StrictText;
import tools.jackson.databind.annotation.JsonDeserialize;

public record CreateAccountRequest(
        @NotBlank @Size(max = 60) @Schema(example = "Savings") String accountName,
        @NotBlank @Pattern(regexp = "[0-9]{1,17}(\\.[0-9]{1,2})?",
                message = "Enter a non-negative amount with up to 17 integer digits and two decimal places.")
        @Schema(type = "string", example = "1250.50")
        @JsonDeserialize(using = StrictText.class) String initialBalance) {

    public CreateAccountRequest {
        accountName = accountName == null ? null : accountName.strip();
    }
}
