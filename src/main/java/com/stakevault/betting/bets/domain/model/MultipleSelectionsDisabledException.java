package com.stakevault.betting.bets.domain.model;

public class MultipleSelectionsDisabledException extends LocalizedRuntimeException {

	public MultipleSelectionsDisabledException(int count) {
		super("multiple selections are disabled, got " + count, count);
	}

	@Override
	public String messageKey() {
		return "error.multiple-selections-disabled";
	}

	@Override
	public int httpStatusCode() {
		return 422;
	}
}
