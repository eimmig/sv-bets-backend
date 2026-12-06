package com.stakevault.betting.bets.adapter.out.persistence;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import com.stakevault.betting.bets.domain.model.Bet;
import com.stakevault.betting.bets.domain.model.BetStatus;
import com.stakevault.betting.bets.domain.model.BetType;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "bet")
@Getter
@NoArgsConstructor
public class BetJpaEntity extends AbstractJpaEntity {

	@Column(name = "betting_house_id", nullable = false)
	private UUID bettingHouseId;

	@Column(name = "tipster_id")
	private UUID tipsterId;

	@Column(name = "created_by_user_id", nullable = false)
	private UUID createdByUserId;

	@Column(name = "ticket_number")
	private String ticketNumber;

	private String description;

	@Column(name = "bet_type")
	private BetType betType;

	@Column(nullable = false)
	private BigDecimal stake;

	@Column(nullable = false)
	private BigDecimal odd;

	@Column(nullable = false)
	private BetStatus status;

	@Column(name = "bet_date", nullable = false)
	private Instant betDate;

	@Column(name = "idempotency_key")
	private String idempotencyKey;

	public BetJpaEntity(Bet bet) {
		super(bet.id());
		this.bettingHouseId = bet.bettingHouseId();
		this.tipsterId = bet.tipsterId();
		this.createdByUserId = bet.createdByUserId();
		this.ticketNumber = bet.ticketNumber();
		this.description = bet.description();
		this.betType = bet.betType();
		this.stake = bet.stake();
		this.odd = bet.odd();
		this.status = bet.status();
		this.betDate = bet.betDate();
		this.idempotencyKey = bet.idempotencyKey();
	}
}
