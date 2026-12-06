package com.stakevault.betting.bets.domain.model;

import java.util.List;

public record BetDimensionNames(String bettingHouseName, String tipsterName, List<SelectionNames> selections) {

	public BetDimensionNames {
		selections = List.copyOf(selections);
	}

	public String sportName() {
		return selections.getFirst().sportName();
	}

	public String leagueName() {
		return selections.getFirst().leagueName();
	}

	public String marketName() {
		return selections.getFirst().marketName();
	}

	public String team1Name() {
		return selections.getFirst().team1Name();
	}

	public String team2Name() {
		return selections.getFirst().team2Name();
	}
}
