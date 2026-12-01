DROP TABLE IF EXISTS app_metadata;

CREATE TABLE accounts (
    id           BIGSERIAL PRIMARY KEY,
    owner_name   VARCHAR(100)   NOT NULL,
    currency     VARCHAR(3)     NOT NULL,
    account_type VARCHAR(10)    NOT NULL DEFAULT 'USER',
    balance      NUMERIC(19, 4) NOT NULL DEFAULT 0,
    version      BIGINT         NOT NULL DEFAULT 0,
    created_at   TIMESTAMPTZ    NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ    NOT NULL DEFAULT now(),
    CONSTRAINT chk_accounts_type CHECK (account_type IN ('USER', 'SYSTEM')),
    CONSTRAINT chk_accounts_balance CHECK (account_type = 'SYSTEM' OR balance >= 0)
);

CREATE TABLE transfers (
    id              BIGSERIAL PRIMARY KEY,
    idempotency_key VARCHAR(64) UNIQUE,
    from_account_id BIGINT         NOT NULL REFERENCES accounts (id),
    to_account_id   BIGINT         NOT NULL REFERENCES accounts (id),
    amount          NUMERIC(19, 4) NOT NULL,
    currency        VARCHAR(3)     NOT NULL,
    status          VARCHAR(20)    NOT NULL,
    failure_reason  VARCHAR(255),
    created_at      TIMESTAMPTZ    NOT NULL DEFAULT now(),
    completed_at    TIMESTAMPTZ,
    CONSTRAINT chk_transfers_amount CHECK (amount > 0),
    CONSTRAINT chk_transfers_accounts CHECK (from_account_id <> to_account_id),
    CONSTRAINT chk_transfers_status CHECK (status IN ('PENDING', 'COMPLETED', 'FAILED'))
);

CREATE TABLE ledger_entries (
    id            BIGSERIAL PRIMARY KEY,
    transfer_id   BIGINT         NOT NULL REFERENCES transfers (id),
    account_id    BIGINT         NOT NULL REFERENCES accounts (id),
    direction     VARCHAR(6)     NOT NULL,
    amount        NUMERIC(19, 4) NOT NULL,
    balance_after NUMERIC(19, 4) NOT NULL,
    created_at    TIMESTAMPTZ    NOT NULL DEFAULT now(),
    CONSTRAINT chk_ledger_amount CHECK (amount > 0),
    CONSTRAINT chk_ledger_direction CHECK (direction IN ('DEBIT', 'CREDIT'))
);

CREATE INDEX idx_ledger_entries_account_created ON ledger_entries (account_id, created_at DESC);
CREATE INDEX idx_ledger_entries_transfer ON ledger_entries (transfer_id);