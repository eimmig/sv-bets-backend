package com.stakevault.betting.bets.adapter.out.persistence;

import java.util.Locale;

import com.stakevault.betting.bets.domain.model.MarketKind;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = true)
public class MarketKindAttributeConverter implements AttributeConverter<MarketKind, String> {

	@Override
	public String convertToDatabaseColumn(MarketKind kind) {
		return kind == null ? null : kind.name().toLowerCase(Locale.ROOT);
	}

	@Override
	public MarketKind convertToEntityAttribute(String dbValue) {
		return dbValue == null ? null : MarketKind.valueOf(dbValue.toUpperCase(Locale.ROOT));
	}
}
