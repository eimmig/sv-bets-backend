package com.stakevault.betting.bets.adapter.out.messaging;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.stakevault.betting.bets.domain.model.Bet;
import com.stakevault.betting.bets.domain.model.BetDimensionNames;
import com.stakevault.betting.bets.domain.model.BetResult;
import com.stakevault.betting.bets.domain.model.BetStatus;
import com.stakevault.betting.bets.domain.model.BetType;
import com.stakevault.betting.bets.domain.model.PlayType;

public record BetSettledV2Payload(UUID betId, UUID bettingHouseId, String bettingHouseName, UUID tipsterId,
		String tipsterName, BetType betType, PlayType playType, BigDecimal stake, BigDecimal odd, BetStatus status,
		BigDecimal profit, Instant betDate, Instant settledAt, List<SelectionPayload> selections) {

	static BetSettledV2Payload from(Bet bet, BetResult result, BetDimensionNames dimensionNames) {
		return new BetSettledV2Payload(bet.id(), bet.bettingHouseId(), dimensionNames.bettingHouseName(),
				bet.tipsterId(), dimensionNames.tipsterName(), bet.betType(), bet.playType(), bet.stake(), bet.odd(),
				bet.status(), result.profit(), bet.betDate(), result.settledAt(),
				SelectionPayload.listFrom(bet, dimensionNames));
	}
}
