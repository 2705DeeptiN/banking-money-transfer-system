package com.banking;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import java.sql.SQLException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import org.springframework.dao.DataAccessException;

@Transactional
class AccountSchemaTest extends MySqlIntegrationTest {
    @Autowired JdbcTemplate jdbc;

    @Test
    void databaseEnforcesOwnershipReferencesNumbersAndMoneyConstraints() {
        jdbc.update("""
                INSERT INTO users(full_name,email,password_hash,created_at,updated_at)
                VALUES ('Schema Test','schema@example.com',UUID(),NOW(),NOW())
                """);
        long owner = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        String insert = """
                INSERT INTO accounts(user_id,account_number,account_name,balance,currency,created_at,updated_at)
                VALUES (?,?,'Sample',?,?,NOW(),NOW())
                """;
        jdbc.update(insert, owner, "000000000123", 0, "INR");
        assertRejected(1062, insert, owner, "000000000123", 0, "INR");
        assertRejected(3819, insert, owner, "invalid", 0, "INR");
        assertRejected(3819, insert, owner, "000000000124", -1, "INR");
        assertRejected(3819, insert, owner, "000000000124", 0, "USD");
        assertRejected(1452, insert, -1, "000000000124", 0, "INR");
    }

    private void assertRejected(int code, String sql, Object... args) {
        var failure = catchThrowableOfType(DataAccessException.class, () -> jdbc.update(sql, args));
        assertThat(failure.getMostSpecificCause()).isInstanceOfSatisfying(SQLException.class,
                error -> assertThat(error.getErrorCode()).isEqualTo(code));
    }
}
