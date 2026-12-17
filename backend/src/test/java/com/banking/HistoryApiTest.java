package com.banking;

import com.banking.transfer.service.TransferException;
import com.banking.user.entity.User;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class HistoryApiTest extends TransferFixture {
    private static final String ALL = "/api/v1/transactions";
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;

    private String path(BankAccount account) {
        return "/api/v1/accounts/" + account.id() + "/transactions";
    }

    private ResultActions read(long user, String path) throws Exception {
        return mvc.perform(get(path).header("Authorization", "Bearer " + tokens.issue(user)));
    }

    @Test
    void openingIsPrivateCreditAndZeroFundingHasNoActivity() throws Exception {
        var response = read(owner, path(source)).andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].type").value("OPENING_BALANCE"))
                .andExpect(jsonPath("$.content[0].direction").value("CREDIT"))
                .andExpect(jsonPath("$.content[0].amount").isString())
                .andExpect(jsonPath("$.content[0].amount").value("1000.00"))
                .andExpect(jsonPath("$.content[0].destinationAccountNumber").value(source.number()))
                .andExpect(jsonPath("$.content[0].sourceAccountNumber").isEmpty())
                .andExpect(jsonPath("$.totalElements").value(1)).andReturn().getResponse();
        String reference = mapper.readTree(response.getContentAsByteArray()).get("content")
                .get(0).get("referenceNumber").asString();
        read(owner, ALL + "/" + reference).andExpect(status().isOk())
                .andExpect(jsonPath("$.direction").value("CREDIT"));
        read(other, ALL + "/" + reference).andExpect(status().isNotFound());
        for (String route : List.of(ALL, path(destination))) {
            read(other, route).andExpect(status().isOk()).andExpect(jsonPath("$.content").isEmpty())
                    .andExpect(jsonPath("$.totalElements").value(0)).andExpect(jsonPath("$.totalPages").value(0));
        }
    }

    @Test
    void bothParticipantsSeeTheirOwnDirectionAndSafeReceipt() throws Exception {
        var transfer = transfers.transfer(owner, key, request(source, destination, "35.07"));
        for (long user : new long[]{owner, other}) {
            String direction = user == owner ? "DEBIT" : "CREDIT";
            for (String route : List.of(ALL, path(user == owner ? source : destination))) {
                read(user, route).andExpect(status().isOk())
                        .andExpect(jsonPath("$.content[0].referenceNumber").value(transfer.referenceNumber()))
                        .andExpect(jsonPath("$.content[0].direction").value(direction));
            }
            var receipt = read(user, ALL + "/" + transfer.referenceNumber()).andExpect(status().isOk())
                    .andExpect(jsonPath("$.direction").value(direction))
                    .andExpect(jsonPath("$.sourceAccountNumber").value(source.number()))
                    .andExpect(jsonPath("$.destinationAccountNumber").value(destination.number()))
                    .andExpect(jsonPath("$.amount").value("35.07"))
                    .andExpect(jsonPath("$.description").value("Example transfer"))
                    .andExpect(jsonPath("$.currency").value("INR"))
                    .andExpect(jsonPath("$.createdAt").exists()).andReturn().getResponse();
            assertThat(mapper.readTree(receipt.getContentAsByteArray()).propertyNames()).containsExactlyInAnyOrder(
                    "referenceNumber", "type", "amount", "direction", "sourceAccountNumber",
                    "destinationAccountNumber", "description", "currency", "createdAt");
        }
    }

    @Test
    void internalAppearsOnceWithAccountRelativeDirections() throws Exception {
        var savings = open(owner, "0");
        var transfer = transfers.transfer(owner, key, request(source, savings, "100"));
        read(owner, path(source)).andExpect(jsonPath("$.content[0].direction").value("DEBIT"));
        read(owner, path(savings)).andExpect(jsonPath("$.content[0].direction").value("CREDIT"));
        read(owner, ALL).andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].direction").value("INTERNAL"))
                .andExpect(jsonPath("$.content[1].type").value("OPENING_BALANCE"));
        read(owner, ALL + "/" + transfer.referenceNumber()).andExpect(jsonPath("$.direction").value("INTERNAL"));
    }

    @Test
    void inaccessibleAndUnknownReferencesAreIndistinguishable() throws Exception {
        var transfer = transfers.transfer(owner, key, request(source, destination, "10"));
        long outsider = users.saveAndFlush(new User("Outsider", UUID.randomUUID() + "@example.com",
                UUID.randomUUID().toString())).getId();
        read(outsider, ALL).andExpect(jsonPath("$.totalElements").value(0));
        read(other, path(source)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ACCOUNT_NOT_FOUND"));
        for (String ref : List.of(transfer.referenceNumber(), UUID.randomUUID().toString())) {
            read(outsider, ALL + "/" + ref).andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("TRANSACTION_NOT_FOUND"));
        }
        for (String route : List.of(path(source), ALL, ALL + "/" + transfer.referenceNumber())) {
            mvc.perform(get(route)).andExpect(status().isUnauthorized());
        }
    }

    @Test
    void failedTransferIsAbsentAndCommittedRetryAppearsImmediately() throws Exception {
        assertThatThrownBy(() -> transfers.transfer(owner, key, request(source, destination, "1001")))
                .isInstanceOf(TransferException.class);
        read(owner, ALL).andExpect(jsonPath("$.totalElements").value(1));
        read(other, ALL).andExpect(jsonPath("$.totalElements").value(0));
        var completed = transfers.transfer(owner, key, request(source, destination, "5"));
        read(other, ALL).andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].referenceNumber").value(completed.referenceNumber()));
    }

    @Test
    void defaultPageAndPartialFinalPageHaveStableCounts() throws Exception {
        for (int i = 1; i <= 11; i++) {
            var receipt = transfers.transfer(owner, UUID.randomUUID(), request(source, destination, Integer.toString(i)));
            // Pin timestamps independently of Docker clock adjustments. The newest row has the lowest ID.
            jdbc.update("UPDATE transactions SET created_at = ? WHERE reference_number = ?",
                    java.time.LocalDateTime.of(2026, 1, 1, 0, 0).minusSeconds(i), receipt.referenceNumber());
        }
        for (String route : List.of(ALL, path(destination))) {
            read(other, route).andExpect(status().isOk()).andExpect(jsonPath("$.page").value(0))
                    .andExpect(jsonPath("$.size").value(10)).andExpect(jsonPath("$.content.length()").value(10))
                    .andExpect(jsonPath("$.totalElements").value(11)).andExpect(jsonPath("$.totalPages").value(2))
                    .andExpect(jsonPath("$.content[0].amount").value("1.00"));
            read(other, route + "?page=1").andExpect(jsonPath("$.content.length()").value(1))
                    .andExpect(jsonPath("$.content[0].amount").value("11.00"))
                    .andExpect(jsonPath("$.totalElements").value(11));
            read(other, route + "?page=2").andExpect(jsonPath("$.content").isEmpty())
                    .andExpect(jsonPath("$.totalElements").value(11));
        }
    }

    @Test
    void rejectsInvalidPaginationAndReference() throws Exception {
        for (String route : List.of(ALL, path(source))) {
            read(owner, route + "?size=100").andExpect(status().isOk());
            for (String query : List.of("?page=-1", "?size=0", "?size=101", "?page=x")) {
                read(owner, route + query).andExpect(status().isBadRequest());
            }
        }
        read(owner, ALL + "/invalid").andExpect(status().isBadRequest());
    }
}
