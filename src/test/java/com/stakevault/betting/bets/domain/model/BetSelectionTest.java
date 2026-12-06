package com.stakevault.betting.bets.domain.model;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.UUID;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class BetSelectionTest {

	private static BetSelection selection(Pick pick, String pickText, String line, String odd) {
		return new BetSelection(UUID.randomUUID(), 1, UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), null,
				null, pick, pickText, line == null ? null : new BigDecimal(line), odd == null ? null : new BigDecimal(odd),
				BetStatus.PENDING);
	}

	@ParameterizedTest
	@CsvSource(nullValues = "null", value = {
			"TOTAL, OVER, null, 2.5", "TOTAL, UNDER, null, 0.5", "HANDICAP, HOME, null, -1.25",
			"HANDICAP, AWAY, null, 0.75", "RESULT, HOME, null, null", "RESULT, DRAW, null, null",
			"RESULT, AWAY, null, null", "YES_NO, YES, null, null", "YES_NO, NO, null, null",
			"OTHER, OTHER, Ambas marcam e mais de 2.5, null", "OTHER, OVER, null, 9.5", "OTHER, null, null, null",
			"TOTAL, null, null, null", "HANDICAP, null, null, null" })
	void shouldAcceptAPickThatFitsTheMarketKind(MarketKind kind, Pick pick, String pickText, String line) {
		assertThatCode(() -> selection(pick, pickText, line, null).checkAgainst(kind)).doesNotThrowAnyException();
	}

	@ParameterizedTest
	@CsvSource(nullValues = "null", value = { "TOTAL, HOME", "HANDICAP, DRAW", "RESULT, OVER", "YES_NO, HOME",
			"TOTAL, OTHER" })
	void shouldRejectAPickOutsideTheMarketKind(MarketKind kind, Pick pick) {
		assertThatThrownBy(() -> selection(pick, "texto", "1.5", null).checkAgainst(kind))
				.isInstanceOf(InvalidPickException.class);
	}

	@ParameterizedTest
	@CsvSource(nullValues = "null", value = { "null", "' '" })
	void shouldRejectAnOtherPickWithoutText(String pickText) {
		assertThatThrownBy(() -> selection(Pick.OTHER, pickText, null, null).checkAgainst(MarketKind.OTHER))
				.isInstanceOf(InvalidPickException.class);
	}

	@ParameterizedTest
	@CsvSource(nullValues = "null", value = { "TOTAL, OVER, null", "HANDICAP, HOME, null", "RESULT, HOME, 1.5",
			"YES_NO, YES, 0.5", "RESULT, null, 1.5" })
	void shouldRejectAMissingOrMisplacedLine(MarketKind kind, Pick pick, String line) {
		assertThatThrownBy(() -> selection(pick, null, line, null).checkAgainst(kind))
				.isInstanceOf(InvalidLineException.class);
	}

	@ParameterizedTest
	@CsvSource({ "1.00", "0.50" })
	void shouldRejectASelectionOddNotAboveOne(String odd) {
		assertThatThrownBy(() -> selection(null, null, null, odd).checkAgainst(MarketKind.OTHER))
				.isInstanceOf(InvalidOddException.class);
	}
}
