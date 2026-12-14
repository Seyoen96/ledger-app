-- V3 seeded one system account per currency; add seven more so that each currency has eight
DROP INDEX IF EXISTS uq_accounts_system_per_currency;

INSERT INTO accounts (owner_name, currency, account_type, balance)
SELECT 'SYSTEM', c.currency, 'SYSTEM', 0
FROM (VALUES ('NOK'), ('EUR'), ('USD'), ('KRW')) AS c(currency)
         CROSS JOIN generate_series(1, 7);

CREATE INDEX idx_accounts_type_currency ON accounts (account_type, currency);