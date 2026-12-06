package com.stakevault.betting.bets.domain.port.in;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.stakevault.betting.bets.domain.model.BetType;

public interface BetFields {
	UUID bettingHouseId();

	UUID tipsterId();

	String ticketNumber();

	String description();

	BetType betType();

	BigDecimal stake();

	BigDecimal odd();

	Instant betDate();

	List<SelectionDetails> selectionDetails();

	boolean flatFormat();
}
