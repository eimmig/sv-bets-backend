package com.stakevault.betting.bets.adapter.in.web;

import java.math.BigDecimal;
import java.util.UUID;

import com.stakevault.betting.bets.domain.model.BetSelection;
import com.stakevault.betting.bets.domain.model.BetStatus;
import com.stakevault.betting.bets.domain.model.Pick;

public record SelectionResponse(UUID id, int position, UUID sportId, UUID leagueId, UUID marketId, UUID team1Id,
		UUID team2Id, Pick pick, String pickText, BigDecimal line, BigDecimal odd, BetStatus status) {

	static SelectionResponse from(BetSelection selection) {
		return new SelectionResponse(selection.id(), selection.position(), selection.sportId(), selection.leagueId(),
				selection.marketId(), selection.team1Id(), selection.team2Id(), selection.pick(), selection.pickText(),
				selection.line(), selection.odd(), selection.status());
	}
}
