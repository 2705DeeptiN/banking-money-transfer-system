package com.banking;

import com.banking.transfer.dto.TransferRequest;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class TransferApiTest extends TransferFixture {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    private static final String PATH = "/api/v1/transfers";

    private ResultActions send(long user, Object body, String idempotencyKey) throws Exception {
        var http = post(PATH).contentType("application/json").content(mapper.writeValueAsBytes(body));
        if (user > 0) http.header("Authorization", "Bearer " + tokens.issue(user));
        if (idempotencyKey != null) http.header("Idempotency-Key", idempotencyKey);
        return mvc.perform(http);
    }

    private ResultActions send(TransferRequest body) throws Exception {
        return send(owner, body, key.toString());
    }

    @Test
    void sameOwnerCanMoveExactBalanceAndReplayAfterSourceIsEmpty() throws Exception {
        var savings = open(owner, "10.50");
        var first = send(request(source, savings, "1000")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.amount").value("1000.00"))
                .andReturn().getResponse().getContentAsString();
        send(request(source, savings, "1000.00")).andExpect(status().isCreated()).andExpect(content().string(first));
        assertThat(balance(source)).isZero();
        assertThat(balance(savings)).isEqualByComparingTo("1010.50");
        assertThat(count()).isOne();
    }

    @Test
    void crossUserTransferReturnsOnlyReceiptAndKeysAreScopedToUser() throws Exception {
        var response = send(request(source, destination, "123.45")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.sourceAccountNumber").value(source.number()))
                .andExpect(jsonPath("$.destinationAccountNumber").value(destination.number()))
                .andExpect(jsonPath("$.amount").value("123.45")).andExpect(jsonPath("$.currency").value("INR"))
                .andExpect(jsonPath("$.status").value("SUCCESS")).andReturn().getResponse();
        var receipt = mapper.readTree(response.getContentAsByteArray());
        assertThat(receipt.propertyNames()).containsExactlyInAnyOrder("referenceNumber", "status",
                "sourceAccountNumber", "destinationAccountNumber", "amount", "currency", "description", "createdAt");
        UUID.fromString(receipt.get("referenceNumber").asString());
        assertThat(balance(source)).isEqualByComparingTo("876.55");
        assertThat(balance(destination)).isEqualByComparingTo("123.45");
        send(other, request(destination, source, "0.01"), key.toString()).andExpect(status().isCreated());
        assertThat(count()).isEqualTo(2);
        assertThat(balance(source).add(balance(destination))).isEqualByComparingTo("1000");
    }

    @Test
    void rejectsInsufficientFundsSelfTransferUnknownRecipientAndOverflow() throws Exception {
        send(request(source, destination, "1000.01")).andExpect(status().is(422))
                .andExpect(jsonPath("$.code").value("INSUFFICIENT_FUNDS"));
        send(request(source, source, "1")).andExpect(status().is(422))
                .andExpect(jsonPath("$.code").value("SELF_TRANSFER"));
        send(new TransferRequest(source.id(), "000000000000", "1", null)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RECIPIENT_NOT_FOUND"));
        var full = open(other, "99999999999999999.99");
        send(request(source, full, "0.01")).andExpect(status().is(422))
                .andExpect(jsonPath("$.code").value("BALANCE_LIMIT_EXCEEDED"));
        assertThat(balance(full)).isEqualByComparingTo("99999999999999999.99");
        assertThat(balance(source)).isEqualByComparingTo("1000");
        assertThat(count()).isZero();
    }

    @Test
    void requiresOwnershipAuthenticationAndCanonicalUuidHeader() throws Exception {
        var body = request(source, destination, "1");
        send(other, body, key.toString()).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ACCOUNT_NOT_FOUND"));
        send(0, body, key.toString()).andExpect(status().isUnauthorized());
        send(owner, body, null).andExpect(status().isBadRequest());
        send(owner, body, "1-2-3-4-5").andExpect(status().isBadRequest());
        send(owner, Map.of("sourceAccountId", source.id(), "destinationAccountNumber", destination.number(),
                "amount", 1), key.toString()).andExpect(status().isBadRequest());
        send(new TransferRequest(source.id(), destination.number(), "1", "x".repeat(256)))
                .andExpect(status().isBadRequest());
        assertThat(count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "0.00", "-1", "1.001", "1e2", "NaN", "100000000000000000", ""})
    void rejectsInvalidAmounts(String amount) throws Exception {
        send(request(source, destination, amount)).andExpect(status().isBadRequest());
        assertThat(count()).isZero();
    }

    @Test
    void changedPayloadConflictsEvenWhenNewRecipientDoesNotExist() throws Exception {
        send(request(source, destination, "10")).andExpect(status().isCreated());
        send(request(source, destination, "11")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("IDEMPOTENCY_CONFLICT"));
        send(new TransferRequest(source.id(), destination.number(), "10", null)).andExpect(status().isConflict());
        send(new TransferRequest(source.id(), "000000000000", "10", "Example transfer"))
                .andExpect(status().isConflict());
        send(request(destination, source, "10")).andExpect(status().isConflict());
        assertThat(count()).isOne();
        assertThat(balance(source)).isEqualByComparingTo("990");
    }
}
