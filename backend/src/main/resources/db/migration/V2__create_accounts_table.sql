CREATE TABLE accounts (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    account_number CHAR(12) NOT NULL,
    account_name VARCHAR(60) NOT NULL,
    balance DECIMAL(19,2) NOT NULL,
    currency CHAR(3) COLLATE utf8mb4_bin NOT NULL DEFAULT 'INR',
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    CONSTRAINT fk_accounts_user FOREIGN KEY (user_id) REFERENCES users(id),
    CONSTRAINT uk_accounts_number UNIQUE (account_number),
    CONSTRAINT ck_account_digits CHECK (account_number REGEXP '^[0-9]{12}$'),
    CONSTRAINT ck_account_name CHECK (CHAR_LENGTH(TRIM(account_name)) > 0),
    CONSTRAINT ck_account_balance CHECK (balance >= 0),
    CONSTRAINT ck_account_currency CHECK (currency = 'INR'),
    INDEX ix_accounts_owner (user_id, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
