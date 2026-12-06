ALTER TABLE market
    ADD COLUMN kind VARCHAR(16) NOT NULL DEFAULT 'other',
    ADD CONSTRAINT ck_market_kind CHECK (kind IN ('total', 'handicap', 'result', 'yes_no', 'other'));
