package com.stakevault.betting.bets.adapter.in.web;

import java.math.BigDecimal;
import java.util.UUID;

import com.stakevault.betting.bets.domain.model.Pick;
import com.stakevault.betting.bets.domain.port.in.SelectionDetails;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record SelectionRequest(@NotNull UUID sportId, @NotNull UUID leagueId, @NotNull UUID marketId, UUID team1Id,
		UUID team2Id, Pick pick, @Size(max = 255) String pickText, @Digits(integer = 4, fraction = 2) BigDecimal line,
		@Digits(integer = 17, fraction = 2) BigDecimal odd) {

	SelectionDetails toDetails() {
		return new SelectionDetails(sportId, leagueId, marketId, team1Id, team2Id, pick, pickText, line, odd);
	}
}
