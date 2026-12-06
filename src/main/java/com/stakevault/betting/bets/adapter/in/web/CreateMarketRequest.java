package com.stakevault.betting.bets.adapter.in.web;

import com.stakevault.betting.bets.domain.model.MarketKind;

import jakarta.validation.constraints.NotBlank;

public record CreateMarketRequest(@NotBlank String name, MarketKind kind) {
}
