package com.banking;

import com.banking.account.dto.CreateAccountRequest;
import com.banking.account.repository.AccountRepository;
import com.banking.account.service.AccountException;
import com.banking.account.service.AccountNumberGenerator;
import com.banking.account.service.AccountService;
import com.banking.security.TokenService;
import com.banking.transaction.repository.OpeningBalanceWriter;
import com.banking.user.entity.User;
import com.banking.user.repository.UserRepository;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AccountApiTest extends MySqlIntegrationTest {
    private static final String ROOT = "/api/v1/accounts";
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired JdbcTemplate jdbc;
    @Autowired TokenService tokens;
    @Autowired UserRepository users;
    @Autowired AccountRepository accounts;
    @Autowired OpeningBalanceWriter openings;
    @Autowired TransactionTemplate transaction;
    private long owner;
    private String bearer;

    private long newUser() {
        return users.saveAndFlush(new User("Test Owner", UUID.randomUUID() + "@example.com",
                UUID.randomUUID().toString())).getId();
    }

    @BeforeEach
    void setUp() {
        owner = newUser();
        bearer = "Bearer " + tokens.issue(owner);
    }

    private ResultActions submit(Object amount) throws Exception {
        var body = Map.of("accountName", "  Savings  ", "initialBalance", amount);
        return mvc.perform(post(ROOT).header("Authorization", bearer)
                .contentType("application/json").content(mapper.writeValueAsBytes(body)));
    }

    private JsonNode create(String amount) throws Exception {
        var result = submit(amount).andExpect(status().isCreated())
                .andExpect(jsonPath("$.accountName").value("Savings"))
                .andExpect(jsonPath("$.balance").isString())
                .andExpect(jsonPath("$.currency").value("INR"))
                .andExpect(jsonPath("$.userId").doesNotExist()).andReturn();
        return mapper.readTree(result.getResponse().getContentAsByteArray());
    }

    @Test
    void openingIsRecordedExactlyOnceAndLinkedToOwner() throws Exception {
        var account = create("123.4");
        assertThat(account.get("balance").asString()).isEqualTo("123.40");
        assertThat(account.get("accountNumber").asString()).matches("[0-9]{12}");
        long id = account.get("id").asLong();
        var entry = jdbc.queryForMap("SELECT * FROM transactions WHERE destination_account_id = ?", id);
        assertThat(entry.get("transaction_type")).isEqualTo("OPENING_BALANCE");
        assertThat(entry.get("source_account_id")).isNull();
        assertThat(entry.get("initiated_by")).isEqualTo(owner);
        assertThat(entry.get("amount").toString()).isEqualTo("123.40");
        mvc.perform(get(ROOT + "/" + id).header("Authorization", bearer))
                .andExpect(status().isOk()).andExpect(jsonPath("$.balance").value("123.40"));
    }

    @Test
    void zeroBalanceSkipsOpeningEntry() throws Exception {
        var account = create("0");
        assertThat(account.get("balance").asString()).isEqualTo("0.00");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM transactions WHERE initiated_by = ?",
                Integer.class, owner)).isZero();
    }

    @Test
    void totalUsesExactArithmeticAcrossMultipleDistinctAccounts() throws Exception {
        var first = create("99999999999999999.99");
        var second = create("0.01");
        assertThat(first.get("accountNumber")).isNotEqualTo(second.get("accountNumber"));
        mvc.perform(get(ROOT).header("Authorization", bearer)).andExpect(status().isOk())
                .andExpect(jsonPath("$.accounts.length()").value(2))
                .andExpect(jsonPath("$.totalBalance").isString())
                .andExpect(jsonPath("$.totalBalance").value("100000000000000000.00"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"-1", "0.001", "1.000", "1e3", "NaN", "", "100000000000000000.00"})
    void invalidAmountCreatesNothing(String amount) throws Exception {
        submit(amount).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        assertThat(accounts.findAllByUserIdOrderByIdAsc(owner)).isEmpty();
    }

    @Test
    void rejectsNumericJsonAndInvalidFields() throws Exception {
        submit(123).andExpect(status().isBadRequest());
        mvc.perform(post(ROOT).header("Authorization", bearer).contentType("application/json")
                        .content("{\"accountName\":\"  \"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.accountName").exists())
                .andExpect(jsonPath("$.fieldErrors.initialBalance").exists());
        mvc.perform(get(ROOT + "/0").header("Authorization", bearer)).andExpect(status().isBadRequest());
    }

    @Test
    void otherOwnersCannotDiscoverAccountsOrInfluenceTotals() throws Exception {
        var id = create("100").get("id").asLong();
        String other = "Bearer " + tokens.issue(newUser());
        for (long requested : new long[] {id, Long.MAX_VALUE}) {
            mvc.perform(get(ROOT + "/" + requested).header("Authorization", other))
                    .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("ACCOUNT_NOT_FOUND"));
        }
        mvc.perform(get(ROOT).header("Authorization", other)).andExpect(status().isOk())
                .andExpect(jsonPath("$.accounts").isEmpty()).andExpect(jsonPath("$.totalBalance").value("0.00"));
    }

    @Test
    void everyRouteRequiresABearerToken() throws Exception {
        mvc.perform(post(ROOT)).andExpect(status().isUnauthorized());
        mvc.perform(get(ROOT)).andExpect(status().isUnauthorized());
        mvc.perform(get(ROOT + "/1")).andExpect(status().isUnauthorized());
    }

    @Test
    void collisionRetriesInNewTransactionAndBoundsRepeatedFailures() {
        var numbers = mock(AccountNumberGenerator.class);
        when(numbers.next()).thenReturn("000000000101", "000000000101", "000000000102");
        var service = new AccountService(accounts, numbers, openings, transaction);
        var request = new CreateAccountRequest("Test", "1.00");
        assertThat(service.create(owner, request).accountNumber()).isEqualTo("000000000101");
        assertThat(service.create(owner, request).accountNumber()).isEqualTo("000000000102");
        assertThatThrownBy(() -> service.create(owner, request)).isInstanceOf(AccountException.class);
        assertThat(accounts.findAllByUserIdOrderByIdAsc(owner)).hasSize(2);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM transactions WHERE initiated_by = ?",
                Integer.class, owner)).isEqualTo(2);
    }

    @Test
    void failureAfterInsertingOpeningRollsBackBothRows() {
        var failingWriter = mock(OpeningBalanceWriter.class);
        doAnswer(call -> {
            openings.append(call.getArgument(0));
            throw new IllegalStateException("Forced failure after insert");
        }).when(failingWriter).append(any());
        var service = new AccountService(accounts, new AccountNumberGenerator(), failingWriter, transaction);
        assertThatThrownBy(() -> service.create(owner, new CreateAccountRequest("Test", "5.00")))
                .isInstanceOf(IllegalStateException.class).hasMessage("Forced failure after insert");
        assertThat(accounts.findAllByUserIdOrderByIdAsc(owner)).isEmpty();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM transactions WHERE initiated_by = ?",
                Integer.class, owner)).isZero();
    }
}
