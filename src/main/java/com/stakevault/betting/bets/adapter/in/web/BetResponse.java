package com.stakevault.betting.bets.adapter.in.web;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.stakevault.betting.bets.domain.model.Bet;
import com.stakevault.betting.bets.domain.model.BetSelection;
import com.stakevault.betting.bets.domain.model.BetStatus;
import com.stakevault.betting.bets.domain.model.BetType;
import com.stakevault.betting.bets.domain.model.PlayType;

public record BetResponse(UUID id, UUID bettingHouseId, UUID sportId, UUID leagueId, UUID marketId, UUID tipsterId,
		UUID createdByUserId, String ticketNumber, UUID team1Id, UUID team2Id, String description, BetType betType,
		PlayType playType, BigDecimal stake, BigDecimal odd, BetStatus status, Instant betDate,
		List<SelectionResponse> selections) {

	static BetResponse from(Bet bet) {
		BetSelection single = bet.playType() == PlayType.SINGLE ? bet.firstSelection() : null;
		return new BetResponse(bet.id(), bet.bettingHouseId(), single == null ? null : single.sportId(),
				single == null ? null : single.leagueId(), single == null ? null : single.marketId(), bet.tipsterId(),
				bet.createdByUserId(), bet.ticketNumber(), single == null ? null : single.team1Id(),
				single == null ? null : single.team2Id(), bet.description(), bet.betType(), bet.playType(),
				bet.stake(), bet.odd(), bet.status(), bet.betDate(),
				bet.selections().stream().map(SelectionResponse::from).toList());
	}
}
