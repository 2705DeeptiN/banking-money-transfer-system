ALTER TABLE transactions
    ADD INDEX ix_history_source (source_account_id, created_at DESC, id DESC),
    ADD INDEX ix_history_destination (destination_account_id, created_at DESC, id DESC);
