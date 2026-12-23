CREATE TABLE ledger_accounts (
    id           UUID         PRIMARY KEY,
    -- Readable and unique, e.g. 'FEE_REVENUE' or 'MERCHANT_PAYABLE:<merchant id>'
    code         VARCHAR(64)  NOT NULL UNIQUE,
    type         VARCHAR(16)  NOT NULL CHECK (type IN ('ASSET', 'LIABILITY', 'REVENUE')),
    -- Set only for accounts that belong to one merchant
    merchant_id  UUID         REFERENCES merchants (id)
);

-- Append-only: rows are never updated or deleted. A mistake is corrected by a new, reversing transaction.
CREATE TABLE ledger_entries (
    id              BIGSERIAL    PRIMARY KEY,
    -- Groups the two or more legs of one movement of money; its legs always balance
    transaction_id  UUID         NOT NULL,
    account_id      UUID         NOT NULL REFERENCES ledger_accounts (id),
    payment_id      UUID         REFERENCES payments (id),
    direction       CHAR(1)      NOT NULL CHECK (direction IN ('D', 'C')),
    -- Always positive: the direction says which way the money moved
    amount          BIGINT       NOT NULL CHECK (amount > 0),
    currency        CHAR(3)      NOT NULL,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- Balances are summed per account, and reconciliation reads whole transactions
CREATE INDEX ledger_entries_account_id ON ledger_entries (account_id);
CREATE INDEX ledger_entries_transaction_id ON ledger_entries (transaction_id);

-- Accounts shared by all merchants exist from the start; each merchant's payable account is added on first capture
INSERT INTO ledger_accounts (id, code, type) VALUES
    (gen_random_uuid(), 'CUSTOMER_CLEARING', 'ASSET'),
    (gen_random_uuid(), 'FEE_REVENUE', 'REVENUE');
