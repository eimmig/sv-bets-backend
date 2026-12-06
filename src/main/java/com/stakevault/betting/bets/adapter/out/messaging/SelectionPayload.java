package com.stakevault.betting.bets.adapter.out.messaging;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.stakevault.betting.bets.domain.model.Bet;
import com.stakevault.betting.bets.domain.model.BetDimensionNames;
import com.stakevault.betting.bets.domain.model.BetSelection;
import com.stakevault.betting.bets.domain.model.BetStatus;
import com.stakevault.betting.bets.domain.model.MarketKind;
import com.stakevault.betting.bets.domain.model.Pick;
import com.stakevault.betting.bets.domain.model.SelectionNames;

public record SelectionPayload(UUID selectionId, int position, UUID sportId, String sportName, UUID leagueId,
		String leagueName, UUID marketId, String marketName, MarketKind marketKind, UUID team1Id, String team1Name,
		UUID team2Id, String team2Name, Pick pick, String pickText, BigDecimal line, BigDecimal odd,
		BetStatus status) {

	static List<SelectionPayload> listFrom(Bet bet, BetDimensionNames dimensionNames) {
		List<SelectionPayload> payloads = new ArrayList<>(bet.selections().size());
		for (int i = 0; i < bet.selections().size(); i++) {
			BetSelection selection = bet.selections().get(i);
			SelectionNames names = dimensionNames.selections().get(i);
			payloads.add(new SelectionPayload(selection.id(), selection.position(), selection.sportId(),
					names.sportName(), selection.leagueId(), names.leagueName(), selection.marketId(),
					names.marketName(), names.marketKind(), selection.team1Id(), names.team1Name(),
					selection.team2Id(), names.team2Name(), selection.pick(), selection.pickText(), selection.line(),
					selection.odd(), selection.status()));
		}
		return payloads;
	}
}
