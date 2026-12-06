package com.stakevault.betting.bets.domain.model;

import com.fasterxml.jackson.annotation.JsonProperty;

public enum MarketKind {
	@JsonProperty("total")
	TOTAL,
	@JsonProperty("handicap")
	HANDICAP,
	@JsonProperty("result")
	RESULT,
	@JsonProperty("yes_no")
	YES_NO,
	@JsonProperty("other")
	OTHER
}
