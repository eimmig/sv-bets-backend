package com.stakevault.betting.bets.domain.model;

import java.util.UUID;

public class SelectionsRequiredException extends LocalizedRuntimeException {

	public SelectionsRequiredException(UUID betId) {
		super("bet " + betId + " has several selections and must be edited through selections", betId);
	}

	@Override
	public String messageKey() {
		return "error.selections-required";
	}

	@Override
	public int httpStatusCode() {
		return 422;
	}
}
