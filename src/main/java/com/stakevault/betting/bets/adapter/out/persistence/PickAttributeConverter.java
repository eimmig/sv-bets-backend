package com.stakevault.betting.bets.adapter.out.persistence;

import java.util.Locale;

import com.stakevault.betting.bets.domain.model.Pick;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = true)
public class PickAttributeConverter implements AttributeConverter<Pick, String> {

	@Override
	public String convertToDatabaseColumn(Pick pick) {
		return pick == null ? null : pick.name().toLowerCase(Locale.ROOT);
	}

	@Override
	public Pick convertToEntityAttribute(String dbValue) {
		return dbValue == null ? null : Pick.valueOf(dbValue.toUpperCase(Locale.ROOT));
	}
}
