package com.stakevault.betting.bets.domain.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record Bet(UUID id, UUID bettingHouseId, UUID tipsterId, UUID createdByUserId, String ticketNumber,
		String description, BetType betType, BigDecimal stake, BigDecimal odd, BetStatus status, Instant betDate,
		String idempotencyKey, List<BetSelection> selections) {

	public Bet {
		if (id == null || bettingHouseId == null || createdByUserId == null || stake == null || stake.signum() <= 0
				|| odd == null || odd.compareTo(BigDecimal.ONE) <= 0 || status == null || betDate == null
				|| selections == null || selections.isEmpty()) {
			throw new IllegalArgumentException("dados de bet invalidos");
		}
		selections = List.copyOf(selections);
	}

	public PlayType playType() {
		return selections.size() == 1 ? PlayType.SINGLE : PlayType.MULTIPLE;
	}

	public Bet withSelections(List<BetSelection> newSelections) {
		return new Bet(id, bettingHouseId, tipsterId, createdByUserId, ticketNumber, description, betType, stake, odd,
				status, betDate, idempotencyKey, newSelections);
	}

	public BetSelection firstSelection() {
		return selections.getFirst();
	}
}
