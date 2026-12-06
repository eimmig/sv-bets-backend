-- A aposta passa a ser um bilhete com uma ou mais selecoes; esporte, liga, mercado e times saem da bet.
CREATE TABLE bet_selection (
    id UUID PRIMARY KEY,
    bet_id UUID NOT NULL REFERENCES bet (id) ON DELETE CASCADE,
    position SMALLINT NOT NULL CHECK (position >= 1),
    sport_id UUID NOT NULL REFERENCES sport (id),
    league_id UUID NOT NULL REFERENCES league (id),
    market_id UUID NOT NULL REFERENCES market (id),
    team1_id UUID REFERENCES team (id),
    team2_id UUID REFERENCES team (id),
    pick VARCHAR(16) CHECK (pick IN ('over', 'under', 'home', 'draw', 'away', 'yes', 'no', 'other')),
    pick_text VARCHAR(255),
    line NUMERIC(6, 2),
    odd NUMERIC(19, 2) CHECK (odd > 1),
    status VARCHAR(10) NOT NULL DEFAULT 'pending' CHECK (status IN ('pending', 'won', 'lost', 'void')),
    CONSTRAINT uk_bet_selection_position UNIQUE (bet_id, position)
);

INSERT INTO bet_selection (id, bet_id, position, sport_id, league_id, market_id, team1_id, team2_id, status)
SELECT gen_random_uuid(), id, 1, sport_id, league_id, market_id, team1_id, team2_id, status
FROM bet;

CREATE INDEX idx_bet_selection_sport_id ON bet_selection (sport_id);
CREATE INDEX idx_bet_selection_league_id ON bet_selection (league_id);
CREATE INDEX idx_bet_selection_market_id ON bet_selection (market_id);

ALTER TABLE bet
    DROP COLUMN sport_id,
    DROP COLUMN league_id,
    DROP COLUMN market_id,
    DROP COLUMN team1_id,
    DROP COLUMN team2_id,
    DROP COLUMN play_type;
