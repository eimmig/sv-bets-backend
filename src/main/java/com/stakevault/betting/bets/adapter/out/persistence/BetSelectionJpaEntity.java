package com.stakevault.betting.bets.adapter.out.persistence;

import java.math.BigDecimal;
import java.util.UUID;

import com.stakevault.betting.bets.domain.model.BetSelection;
import com.stakevault.betting.bets.domain.model.BetStatus;
import com.stakevault.betting.bets.domain.model.Pick;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "bet_selection")
@Getter
@NoArgsConstructor
public class BetSelectionJpaEntity extends AbstractJpaEntity {

	@Column(name = "bet_id", nullable = false)
	private UUID betId;

	@Column(nullable = false)
	private int position;

	@Column(name = "sport_id", nullable = false)
	private UUID sportId;

	@Column(name = "league_id", nullable = false)
	private UUID leagueId;

	@Column(name = "market_id", nullable = false)
	private UUID marketId;

	@Column(name = "team1_id")
	private UUID team1Id;

	@Column(name = "team2_id")
	private UUID team2Id;

	private Pick pick;

	@Column(name = "pick_text")
	private String pickText;

	private BigDecimal line;

	private BigDecimal odd;

	@Column(nullable = false)
	private BetStatus status;

	public BetSelectionJpaEntity(UUID betId, BetSelection selection) {
		super(selection.id());
		this.betId = betId;
		this.position = selection.position();
		this.sportId = selection.sportId();
		this.leagueId = selection.leagueId();
		this.marketId = selection.marketId();
		this.team1Id = selection.team1Id();
		this.team2Id = selection.team2Id();
		this.pick = selection.pick();
		this.pickText = selection.pickText();
		this.line = selection.line();
		this.odd = selection.odd();
		this.status = selection.status();
	}

	BetSelection toDomain() {
		return new BetSelection(getId(), position, sportId, leagueId, marketId, team1Id, team2Id, pick, pickText, line,
				odd, status);
	}
}
