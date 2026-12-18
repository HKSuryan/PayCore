CREATE TABLE orders (
    id           UUID        PRIMARY KEY,
    merchant_id  UUID        NOT NULL REFERENCES merchants (id),
    -- Paise, never a decimal type, so amounts are exact
    amount       BIGINT      NOT NULL CHECK (amount > 0),
    currency     CHAR(3)     NOT NULL DEFAULT 'INR',
    -- The merchant's own reference, so they can match our order to theirs
    receipt      VARCHAR(64),
    status       VARCHAR(16) NOT NULL,
    -- Status changes later, and two concurrent changes must not silently overwrite each other
    version      BIGINT      NOT NULL DEFAULT 0,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    -- Postgres treats NULLs as distinct, so orders without a receipt never clash
    UNIQUE (merchant_id, receipt)
);
