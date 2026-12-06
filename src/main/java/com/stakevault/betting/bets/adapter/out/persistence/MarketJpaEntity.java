package com.stakevault.betting.bets.adapter.out.persistence;

import java.util.UUID;

import com.stakevault.betting.bets.domain.model.MarketKind;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "market")
@Getter
@Setter
@NoArgsConstructor
public class MarketJpaEntity extends CatalogJpaEntity {

	@Column(nullable = false)
	private MarketKind kind;

	public MarketJpaEntity(UUID id, String name, MarketKind kind) {
		super(id, name);
		this.kind = kind;
	}
}
