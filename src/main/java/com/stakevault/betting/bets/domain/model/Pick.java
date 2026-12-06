package com.stakevault.betting.bets.domain.model;

import com.fasterxml.jackson.annotation.JsonProperty;

public enum Pick {
	@JsonProperty("over")
	OVER,
	@JsonProperty("under")
	UNDER,
	@JsonProperty("home")
	HOME,
	@JsonProperty("draw")
	DRAW,
	@JsonProperty("away")
	AWAY,
	@JsonProperty("yes")
	YES,
	@JsonProperty("no")
	NO,
	@JsonProperty("other")
	OTHER
}
