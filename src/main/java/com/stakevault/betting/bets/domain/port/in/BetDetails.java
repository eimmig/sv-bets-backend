package com.stakevault.betting.bets.domain.port.in;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.stakevault.betting.bets.domain.model.BetType;

public record BetDetails(UUID bettingHouseId, UUID tipsterId, String ticketNumber, String description,
		BetType betType, BigDecimal stake, BigDecimal odd, Instant betDate, List<SelectionDetails> selections,
		boolean flatFormat) {

	public BetDetails(UUID bettingHouseId, UUID tipsterId, String ticketNumber, String description, BetType betType,
			BigDecimal stake, BigDecimal odd, Instant betDate, List<SelectionDetails> selections) {
		this(bettingHouseId, tipsterId, ticketNumber, description, betType, stake, odd, betDate, selections, false);
	}

	public static BetDetails of(BetFields fields) {
		return new BetDetails(fields.bettingHouseId(), fields.tipsterId(), fields.ticketNumber(), fields.description(),
				fields.betType(), fields.stake(), fields.odd(), fields.betDate(), fields.selectionDetails(),
				fields.flatFormat());
	}
}
