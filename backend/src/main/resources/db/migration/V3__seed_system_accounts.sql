-- 통화마다 SYSTEM 계좌는 하나만 존재할 수 있다
CREATE UNIQUE INDEX uq_accounts_system_per_currency
    ON accounts (currency)
    WHERE account_type = 'SYSTEM';

INSERT INTO accounts (owner_name, currency, account_type, balance) VALUES
    ('SYSTEM', 'NOK', 'SYSTEM', 0),
    ('SYSTEM', 'EUR', 'SYSTEM', 0),
    ('SYSTEM', 'USD', 'SYSTEM', 0),
    ('SYSTEM', 'KRW', 'SYSTEM', 0);