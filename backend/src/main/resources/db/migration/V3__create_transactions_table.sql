CREATE TABLE transactions (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    reference_number CHAR(36) NOT NULL,
    source_account_id BIGINT,
    destination_account_id BIGINT NOT NULL,
    initiated_by BIGINT NOT NULL,
    transaction_type VARCHAR(20) COLLATE utf8mb4_bin NOT NULL,
    amount DECIMAL(19,2) NOT NULL,
    description VARCHAR(255),
    idempotency_key CHAR(36),
    created_at DATETIME(6) NOT NULL,
    CONSTRAINT uk_transactions_reference UNIQUE (reference_number),
    CONSTRAINT uk_transactions_request UNIQUE (initiated_by, idempotency_key),
    CONSTRAINT fk_transactions_source FOREIGN KEY (source_account_id) REFERENCES accounts(id),
    CONSTRAINT fk_transactions_destination FOREIGN KEY (destination_account_id) REFERENCES accounts(id),
    CONSTRAINT fk_transactions_user FOREIGN KEY (initiated_by) REFERENCES users(id),
    CONSTRAINT ck_transactions_amount CHECK (amount > 0),
    CONSTRAINT ck_transactions_shape CHECK (
        (transaction_type = 'OPENING_BALANCE' AND source_account_id IS NULL AND idempotency_key IS NULL)
        OR (transaction_type = 'TRANSFER' AND source_account_id IS NOT NULL
            AND source_account_id <> destination_account_id AND idempotency_key IS NOT NULL)
    ),
    UNIQUE INDEX uk_one_opening_per_account
        ((CASE WHEN transaction_type = 'OPENING_BALANCE' THEN destination_account_id ELSE NULL END))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
