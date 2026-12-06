package com.stakevault.betting.bets.adapter.out.messaging;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.InputStream;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.networknt.schema.JsonSchema;
import com.networknt.schema.JsonSchemaFactory;
import com.networknt.schema.SpecVersion;
import com.stakevault.betting.bets.config.TenantContextScope;
import com.stakevault.betting.bets.domain.model.Bet;
import com.stakevault.betting.bets.domain.model.BetStatus;
import com.stakevault.betting.bets.domain.model.BetType;
import com.stakevault.betting.bets.domain.model.BettingHouse;
import com.stakevault.betting.bets.domain.model.League;
import com.stakevault.betting.bets.domain.model.Market;
import com.stakevault.betting.bets.domain.model.MarketKind;
import com.stakevault.betting.bets.domain.model.Pick;
import com.stakevault.betting.bets.domain.model.Sport;
import com.stakevault.betting.bets.domain.model.Team;
import com.stakevault.betting.bets.domain.port.in.BetDetails;
import com.stakevault.betting.bets.domain.port.in.BetUseCase;
import com.stakevault.betting.bets.domain.port.in.CreateBetCommand;
import com.stakevault.betting.bets.domain.port.in.ProvisionTenantSchemaUseCase;
import com.stakevault.betting.bets.domain.port.in.SelectionDetails;
import com.stakevault.betting.bets.domain.port.out.BettingHouseRepository;
import com.stakevault.betting.bets.domain.port.out.LeagueRepository;
import com.stakevault.betting.bets.domain.port.out.MarketRepository;
import com.stakevault.betting.bets.domain.port.out.SportRepository;
import com.stakevault.betting.bets.domain.port.out.TeamRepository;
import com.stakevault.betting.bets.support.TenantSchemaIntegrationSupport;

@TestPropertySource(properties = "bets.multiple-selections.enabled=true")
class OutboxBetEventPublisherV2IntegrationTest extends TenantSchemaIntegrationSupport {

	private final BetUseCase bets;
	private final BettingHouseRepository bettingHouseRepository;
	private final SportRepository sportRepository;
	private final LeagueRepository leagueRepository;
	private final MarketRepository marketRepository;
	private final TeamRepository teamRepository;

	OutboxBetEventPublisherV2IntegrationTest(ProvisionTenantSchemaUseCase provisionTenantSchema,
			JdbcTemplate jdbcTemplate, BetUseCase bets, BettingHouseRepository bettingHouseRepository,
			SportRepository sportRepository, LeagueRepository leagueRepository, MarketRepository marketRepository,
			TeamRepository teamRepository) {
		super(provisionTenantSchema, jdbcTemplate);
		this.bets = bets;
		this.bettingHouseRepository = bettingHouseRepository;
		this.sportRepository = sportRepository;
		this.leagueRepository = leagueRepository;
		this.marketRepository = marketRepository;
		this.teamRepository = teamRepository;
	}

	@AfterEach
	void clearOutbox() {
		jdbcTemplate.update("DELETE FROM public.outbox_event WHERE tenant_slug = ?", tenantSlug);
	}

	private List<String> outboxBodies() {
		return jdbcTemplate.queryForList("SELECT payload FROM public.outbox_event WHERE tenant_slug = ? ORDER BY id",
				String.class, tenantSlug);
	}

	private JsonNode validate(String body, String schemaResourcePath) throws Exception {
		JsonNode node = new ObjectMapper().readTree(body);
		try (InputStream schemaStream = getClass().getResourceAsStream(schemaResourcePath)) {
			JsonSchema schema = JsonSchemaFactory.getInstance(SpecVersion.VersionFlag.V7).getSchema(schemaStream);
			var errors = schema.validate(node);
			assertThat(errors).as("schema validation errors: %s", errors).isEmpty();
		}
		return node;
	}

	private Bet createMultiple() {
		String suffix = UUID.randomUUID().toString();
		UUID houseId = bettingHouseRepository
				.save(new BettingHouse(UUID.randomUUID(), "House-" + suffix, BigDecimal.ZERO, Instant.now())).id();
		UUID football = sportRepository.save(new Sport(UUID.randomUUID(), "Football-" + suffix)).id();
		UUID basketball = sportRepository.save(new Sport(UUID.randomUUID(), "Basketball-" + suffix)).id();
		UUID league = leagueRepository.save(new League(UUID.randomUUID(), "League-" + suffix)).id();
		UUID goals = marketRepository.save(new Market(UUID.randomUUID(), "Goals-" + suffix, MarketKind.TOTAL)).id();
		UUID winner = marketRepository.save(new Market(UUID.randomUUID(), "Winner-" + suffix, MarketKind.RESULT)).id();
		UUID home = teamRepository.save(new Team(UUID.randomUUID(), "Home-" + suffix, basketball)).id();
		return bets.create(new CreateBetCommand(UUID.randomUUID(),
				new BetDetails(houseId, null, "T-1", null, BetType.PRE, BigDecimal.valueOf(100), BigDecimal.valueOf(3.5),
						Instant.parse("2026-09-06T12:00:00Z"),
						List.of(new SelectionDetails(football, league, goals, null, null, Pick.OVER, null,
								new BigDecimal("2.5"), new BigDecimal("1.9")),
								new SelectionDetails(basketball, league, winner, home, null, Pick.HOME, null, null,
										null))),
				null)).bet();
	}

	@Test
	void shouldRecordBetCreatedV2WithEveryLegMatchingTheSchema() throws Exception {
		try (var _ = TenantContextScope.open(schema)) {
			Bet bet = createMultiple();

			List<String> bodies = outboxBodies();
			assertThat(bodies).hasSize(1);
			JsonNode event = validate(bodies.getFirst(), "/contracts/bet-created.v2.schema.json");

			assertThat(event.get("schemaVersion").asInt()).isEqualTo(2);
			JsonNode payload = event.get("payload");
			assertThat(payload.get("betId").asText()).isEqualTo(bet.id().toString());
			assertThat(payload.get("playType").asText()).isEqualTo("multiple");
			assertThat(payload.get("betType").asText()).isEqualTo("pre");
			JsonNode selections = payload.get("selections");
			assertThat(selections).hasSize(2);
			assertThat(selections.get(0).get("sportName").asText()).startsWith("Football-");
			assertThat(selections.get(0).get("marketKind").asText()).isEqualTo("total");
			assertThat(selections.get(0).get("pick").asText()).isEqualTo("over");
			assertThat(selections.get(0).get("line").decimalValue()).isEqualByComparingTo("2.5");
			assertThat(selections.get(1).get("sportName").asText()).startsWith("Basketball-");
			assertThat(selections.get(1).get("team1Name").asText()).startsWith("Home-");
			assertThat(selections.get(1).get("odd").isNull()).isTrue();
		}
	}

	@Test
	void shouldRecordBetSettledV2WithTheBetDateMatchingTheSchema() throws Exception {
		try (var _ = TenantContextScope.open(schema)) {
			Bet bet = createMultiple();

			bets.updateStatus(bet.id(), BetStatus.LOST, UUID.randomUUID());

			List<String> bodies = outboxBodies();
			assertThat(bodies).hasSize(2);
			JsonNode event = validate(bodies.get(1), "/contracts/bet-settled.v2.schema.json");
			assertThat(event.get("schemaVersion").asInt()).isEqualTo(2);
			JsonNode payload = event.get("payload");
			assertThat(payload.get("status").asText()).isEqualTo("lost");
			assertThat(payload.get("profit").decimalValue()).isEqualByComparingTo("-100");
			assertThat(payload.get("betDate").asText()).isEqualTo("2026-09-06T12:00:00Z");
			assertThat(payload.get("selections")).hasSize(2);
		}
	}
}
