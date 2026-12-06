package com.stakevault.betting.bets.domain.model;

import java.math.BigDecimal;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;

public record BetSelection(UUID id, int position, UUID sportId, UUID leagueId, UUID marketId, UUID team1Id,
		UUID team2Id, Pick pick, String pickText, BigDecimal line, BigDecimal odd, BetStatus status) {

	public BetSelection {
		if (id == null || position < 1 || sportId == null || leagueId == null || marketId == null
				|| status == null) {
			throw new IllegalArgumentException("dados de selecao invalidos");
		}
	}

	public BetSelection withStatus(BetStatus newStatus) {
		return new BetSelection(id, position, sportId, leagueId, marketId, team1Id, team2Id, pick, pickText, line, odd,
				newStatus);
	}

	public void checkAgainst(MarketKind kind) {
		if (odd != null && odd.compareTo(BigDecimal.ONE) <= 0) {
			throw new InvalidOddException(odd);
		}
		if (pick != null && (!allowedPicks(kind).contains(pick) || pick == Pick.OTHER && isBlank(pickText))) {
			throw new InvalidPickException(pick, kind);
		}
		boolean lineRequired = pick != null && (kind == MarketKind.TOTAL || kind == MarketKind.HANDICAP);
		boolean lineForbidden = kind == MarketKind.RESULT || kind == MarketKind.YES_NO;
		if (line == null && lineRequired || line != null && lineForbidden) {
			throw new InvalidLineException(kind);
		}
	}

	private static Set<Pick> allowedPicks(MarketKind kind) {
		return switch (kind) {
			case TOTAL -> EnumSet.of(Pick.OVER, Pick.UNDER);
			case HANDICAP -> EnumSet.of(Pick.HOME, Pick.AWAY);
			case RESULT -> EnumSet.of(Pick.HOME, Pick.DRAW, Pick.AWAY);
			case YES_NO -> EnumSet.of(Pick.YES, Pick.NO);
			case OTHER -> EnumSet.allOf(Pick.class);
		};
	}

	private static boolean isBlank(String text) {
		return text == null || text.isBlank();
	}
}
