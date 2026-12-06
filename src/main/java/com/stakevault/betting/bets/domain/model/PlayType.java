package com.stakevault.betting.bets.domain.model;

import com.fasterxml.jackson.annotation.JsonProperty;

public enum PlayType {
	@JsonProperty("single")
	SINGLE,
	@JsonProperty("multiple")
	MULTIPLE
}
