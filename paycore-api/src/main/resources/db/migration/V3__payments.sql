CREATE TABLE payments (
    id               UUID         PRIMARY KEY,
    order_id         UUID         NOT NULL REFERENCES orders (id),
    merchant_id      UUID         NOT NULL REFERENCES merchants (id),
    amount           BIGINT       NOT NULL CHECK (amount > 0),
    -- Stored with each payment so the ledger never has to look up the order to know the currency
    currency         CHAR(3)      NOT NULL DEFAULT 'INR',
    amount_refunded  BIGINT       NOT NULL DEFAULT 0 CHECK (amount_refunded >= 0),
    status           VARCHAR(24)  NOT NULL,
    method           VARCHAR(16)  NOT NULL,
    -- The bank's id for this payment, needed to reconcile with the bank
    bank_reference   VARCHAR(64),
    failure_reason   VARCHAR(255),
    -- Two concurrent changes to one payment must not silently overwrite each other
    version          BIGINT       NOT NULL DEFAULT 0,
    created_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    -- Last line of defence against over-refunding, even if the application's own check is bypassed
    CHECK (amount_refunded <= amount)
);
