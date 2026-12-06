package com.stakevault.betting.bets.domain.model;

import java.util.Locale;

public class InvalidLineException extends LocalizedRuntimeException {

	public InvalidLineException(MarketKind kind) {
		super("invalid line for market kind " + kind, kind.name().toLowerCase(Locale.ROOT));
	}

	@Override
	public String messageKey() {
		return "error.invalid-line";
	}

	@Override
	public int httpStatusCode() {
		return 422;
	}
}
