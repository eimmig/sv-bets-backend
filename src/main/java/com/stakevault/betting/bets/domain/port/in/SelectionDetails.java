package com.stakevault.betting.bets.domain.port.in;

import java.math.BigDecimal;
import java.util.UUID;

import com.stakevault.betting.bets.domain.model.Pick;

public record SelectionDetails(UUID sportId, UUID leagueId, UUID marketId, UUID team1Id, UUID team2Id, Pick pick,
		String pickText, BigDecimal line, BigDecimal odd) {
}
