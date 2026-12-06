package com.stakevault.betting.bets.domain.model;

import java.util.Locale;

public class InvalidPickException extends LocalizedRuntimeException {

	public InvalidPickException(Pick pick, MarketKind kind) {
		super("invalid pick " + pick + " for market kind " + kind, pick.name().toLowerCase(Locale.ROOT),
				kind.name().toLowerCase(Locale.ROOT));
	}

	@Override
	public String messageKey() {
		return "error.invalid-pick";
	}

	@Override
	public int httpStatusCode() {
		return 422;
	}
}
