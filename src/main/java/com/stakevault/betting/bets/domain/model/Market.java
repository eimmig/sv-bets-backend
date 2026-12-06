package com.stakevault.betting.bets.domain.model;

import java.util.UUID;

public record Market(UUID id, String name, MarketKind kind) {

	public Market {
		if (id == null || name == null || name.isBlank() || kind == null) {
			throw new IllegalArgumentException("dados de market invalidos");
		}
	}

	public Market(UUID id, String name) {
		this(id, name, MarketKind.OTHER);
	}
}
