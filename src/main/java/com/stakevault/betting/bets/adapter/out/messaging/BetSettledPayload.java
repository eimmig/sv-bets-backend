package com.stakevault.betting.bets.adapter.out.messaging;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import com.stakevault.betting.bets.domain.model.Bet;
import com.stakevault.betting.bets.domain.model.BetDimensionNames;
import com.stakevault.betting.bets.domain.model.BetResult;
import com.stakevault.betting.bets.domain.model.BetSelection;
import com.stakevault.betting.bets.domain.model.BetStatus;

public record BetSettledPayload(UUID betId, UUID bettingHouseId, String bettingHouseName, UUID sportId,
		String sportName, UUID leagueId, String leagueName, UUID marketId, String marketName, UUID tipsterId,
		String tipsterName, UUID team1Id, String team1Name, UUID team2Id, String team2Name, BigDecimal stake,
		BigDecimal odd, BetStatus status, BigDecimal profit, Instant settledAt) {

	static BetSettledPayload from(Bet bet, BetResult result, BetDimensionNames dimensionNames) {
		BetSelection selection = bet.firstSelection();
		return new BetSettledPayload(bet.id(), bet.bettingHouseId(), dimensionNames.bettingHouseName(),
				selection.sportId(), dimensionNames.sportName(), selection.leagueId(), dimensionNames.leagueName(),
				selection.marketId(), dimensionNames.marketName(), bet.tipsterId(), dimensionNames.tipsterName(),
				selection.team1Id(), dimensionNames.team1Name(), selection.team2Id(), dimensionNames.team2Name(),
				bet.stake(),
				bet.odd(), bet.status(), result.profit(), result.settledAt());
	}
}
