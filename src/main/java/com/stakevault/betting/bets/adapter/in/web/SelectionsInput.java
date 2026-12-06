package com.stakevault.betting.bets.adapter.in.web;

import java.util.List;
import java.util.UUID;

import com.stakevault.betting.bets.domain.port.in.SelectionDetails;

final class SelectionsInput {

	static final int MAX_SELECTIONS = 30;

	private SelectionsInput() {
	}

	static boolean isConsistent(List<SelectionRequest> selections, UUID sportId, UUID leagueId, UUID marketId,
			UUID team1Id, UUID team2Id) {
		if (selections != null && !selections.isEmpty()) {
			return sportId == null && leagueId == null && marketId == null && team1Id == null && team2Id == null;
		}
		return sportId != null && leagueId != null && marketId != null;
	}

	static List<SelectionDetails> details(List<SelectionRequest> selections, UUID sportId, UUID leagueId,
			UUID marketId, UUID team1Id, UUID team2Id) {
		if (selections != null && !selections.isEmpty()) {
			return selections.stream().map(SelectionRequest::toDetails).toList();
		}
		return List.of(new SelectionDetails(sportId, leagueId, marketId, team1Id, team2Id, null, null, null, null));
	}
}
