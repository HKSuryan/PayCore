CREATE TABLE merchants (
    id              UUID         PRIMARY KEY,
    name            VARCHAR(120) NOT NULL,
    email           VARCHAR(160) NOT NULL UNIQUE,
    webhook_url     VARCHAR(500),
    -- Kept readable, unlike API keys, because signing a webhook needs the original secret
    webhook_secret  VARCHAR(64)  NOT NULL,
    -- Basis points avoid fractional percentages: 200 = 2.00%
    fee_bps         INT          NOT NULL DEFAULT 200,
    rate_limit_rps  INT          NOT NULL DEFAULT 50,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE api_keys (
    id           UUID        PRIMARY KEY,
    merchant_id  UUID        NOT NULL REFERENCES merchants (id),
    -- Lets merchants tell their keys apart without us storing the key, e.g. 'pk_live_ab12'
    key_prefix   VARCHAR(12) NOT NULL,
    -- SHA-256 of the full key, so a leaked database contains no usable keys
    key_hash     VARCHAR(64) NOT NULL UNIQUE,
    status       VARCHAR(16) NOT NULL,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);
