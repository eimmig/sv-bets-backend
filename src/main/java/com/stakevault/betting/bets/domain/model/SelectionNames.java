package com.stakevault.betting.bets.domain.model;

public record SelectionNames(String sportName, String leagueName, String marketName, MarketKind marketKind,
		String team1Name, String team2Name) {
}
