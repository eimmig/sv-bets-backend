package com.stakevault.betting.bets.adapter.in.web;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.stakevault.betting.bets.domain.model.BetStatus;
import com.stakevault.betting.bets.domain.model.BetType;
import com.stakevault.betting.bets.domain.port.in.BetFields;
import com.stakevault.betting.bets.domain.port.in.SelectionDetails;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateBetRequest(@NotNull UUID bettingHouseId, UUID tipsterId, String ticketNumber, String description,
		BetType betType, @NotNull BigDecimal stake, @NotNull BigDecimal odd, @NotNull Instant betDate,
		@NotNull BetStatus status,
		@Size(max = SelectionsInput.MAX_SELECTIONS) List<@Valid @NotNull SelectionRequest> selections, UUID sportId,
		UUID leagueId, UUID marketId, UUID team1Id, UUID team2Id) implements BetFields {

	@AssertTrue
	public boolean isSelectionsOrFlatFields() {
		return SelectionsInput.isConsistent(selections, sportId, leagueId, marketId, team1Id, team2Id);
	}

	@Override
	public List<SelectionDetails> selectionDetails() {
		return SelectionsInput.details(selections, sportId, leagueId, marketId, team1Id, team2Id);
	}

	@Override
	public boolean flatFormat() {
		return selections == null || selections.isEmpty();
	}
}
