package com.stakevault.betting.bets.adapter.in.web;

import java.util.UUID;

import com.stakevault.betting.bets.domain.model.Market;
import com.stakevault.betting.bets.domain.model.MarketKind;

public record MarketResponse(UUID id, String name, MarketKind kind) {

	static MarketResponse from(Market market) {
		return new MarketResponse(market.id(), market.name(), market.kind());
	}
}
