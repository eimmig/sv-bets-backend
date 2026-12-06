package com.stakevault.betting.bets.adapter.out.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;

import java.io.InputStream;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.networknt.schema.JsonSchema;
import com.networknt.schema.JsonSchemaFactory;
import com.networknt.schema.SpecVersion;
import com.stakevault.betting.bets.config.TenantContextScope;
import com.stakevault.betting.bets.domain.model.BetStatus;
import com.stakevault.betting.bets.domain.model.BetType;
import com.stakevault.betting.bets.domain.model.BettingHouse;
import com.stakevault.betting.bets.domain.model.InvalidStatusTransitionException;
import com.stakevault.betting.bets.domain.model.League;
import com.stakevault.betting.bets.domain.model.Market;
import com.stakevault.betting.bets.domain.model.Sport;
import com.stakevault.betting.bets.domain.model.Team;
import com.stakevault.betting.bets.domain.port.in.BetDetails;
import com.stakevault.betting.bets.domain.port.in.SelectionDetails;
import com.stakevault.betting.bets.domain.port.in.BetUseCase;
import com.stakevault.betting.bets.domain.port.in.CreateBetCommand;
import com.stakevault.betting.bets.domain.port.in.ProvisionTenantSchemaUseCase;
import com.stakevault.betting.bets.domain.port.out.BettingHouseRepository;
import com.stakevault.betting.bets.domain.port.out.LeagueRepository;
import com.stakevault.betting.bets.domain.port.out.MarketRepository;
import com.stakevault.betting.bets.domain.port.out.SportRepository;
import com.stakevault.betting.bets.domain.port.out.TeamRepository;
import com.stakevault.betting.bets.support.TenantSchemaIntegrationSupport;

class OutboxBetEventPublisherIntegrationTest extends TenantSchemaIntegrationSupport {

	@MockitoSpyBean
	private OutboxBetEventPublisher outboxPublisher;

	private final BetUseCase bets;
	private final BettingHouseRepository bettingHouseRepository;
	private final SportRepository sportRepository;
	private final LeagueRepository leagueRepository;
	private final MarketRepository marketRepository;
	private final TeamRepository teamRepository;

	OutboxBetEventPublisherIntegrationTest(ProvisionTenantSchemaUseCase provisionTenantSchema, JdbcTemplate jdbcTemplate,
			BetUseCase bets, BettingHouseRepository bettingHouseRepository,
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

	private record BetFixture(CreateBetCommand command, String bettingHouseName, String sportName, String leagueName,
			String marketName) {
	}

	private BetFixture newCommand(UUID callerId, String idempotencyKey) {
		return newCommand(callerId, idempotencyKey, null);
	}

	private BetFixture newCommand(UUID callerId, String idempotencyKey, BetType betType) {
		String suffix = UUID.randomUUID().toString();
		String bettingHouseName = "House-" + suffix;
		String sportName = "Sport-" + suffix;
		String leagueName = "League-" + suffix;
		String marketName = "Market-" + suffix;
		UUID bettingHouseId = bettingHouseRepository
				.save(new BettingHouse(UUID.randomUUID(), bettingHouseName, BigDecimal.ZERO, Instant.now())).id();
		UUID sportId = sportRepository.save(new Sport(UUID.randomUUID(), sportName)).id();
		UUID leagueId = leagueRepository.save(new League(UUID.randomUUID(), leagueName)).id();
		UUID marketId = marketRepository.save(new Market(UUID.randomUUID(), marketName)).id();
		CreateBetCommand command = new CreateBetCommand(callerId,
				new BetDetails(bettingHouseId, null, null, null, betType, BigDecimal.valueOf(100), BigDecimal.valueOf(1.5), Instant.parse("2026-09-06T12:00:00Z"),
						List.of(new SelectionDetails(sportId, leagueId, marketId, null, null, null, null, null, null))),
				idempotencyKey);
		return new BetFixture(command, bettingHouseName, sportName, leagueName, marketName);
	}

	private record TeamsFixture(CreateBetCommand command, String team1Name, String team2Name) {
	}

	private TeamsFixture newCommandWithTeams(UUID callerId) {
		String suffix = UUID.randomUUID().toString();
		UUID sportId = sportRepository.save(new Sport(UUID.randomUUID(), "Sport-" + suffix)).id();
		UUID bettingHouseId = bettingHouseRepository
				.save(new BettingHouse(UUID.randomUUID(), "House-" + suffix, BigDecimal.ZERO, Instant.now())).id();
		UUID leagueId = leagueRepository.save(new League(UUID.randomUUID(), "League-" + suffix)).id();
		UUID marketId = marketRepository.save(new Market(UUID.randomUUID(), "Market-" + suffix)).id();
		String team1Name = "Furia-" + suffix;
		String team2Name = "Loud-" + suffix;
		UUID team1Id = teamRepository.save(new Team(UUID.randomUUID(), team1Name, sportId)).id();
		UUID team2Id = teamRepository.save(new Team(UUID.randomUUID(), team2Name, sportId)).id();
		CreateBetCommand command = new CreateBetCommand(callerId,
				new BetDetails(bettingHouseId, null, null, null, null, BigDecimal.valueOf(100), BigDecimal.valueOf(1.5), Instant.parse("2026-09-06T12:00:00Z"),
						List.of(new SelectionDetails(sportId, leagueId, marketId, team1Id, team2Id, null, null, null, null))),
				null);
		return new TeamsFixture(command, team1Name, team2Name);
	}

	private List<byte[]> outboxBodies() {
		return jdbcTemplate.queryForList("SELECT payload FROM public.outbox_event WHERE tenant_slug = ? ORDER BY id",
				String.class, tenantSlug).stream().map(String::getBytes).toList();
	}

	@AfterEach
	void clearOutbox() {
		jdbcTemplate.update("DELETE FROM public.outbox_event WHERE tenant_slug = ?", tenantSlug);
	}

	private JsonNode validateAgainstSchema(byte[] body, String schemaResourcePath) throws Exception {
		ObjectMapper objectMapper = new ObjectMapper();
		JsonNode node = objectMapper.readTree(body);
		JsonSchemaFactory factory = JsonSchemaFactory.getInstance(SpecVersion.VersionFlag.V7);
		try (InputStream schemaStream = getClass().getResourceAsStream(schemaResourcePath)) {
			JsonSchema schema = factory.getSchema(schemaStream);
			var errors = schema.validate(node);
			assertThat(errors).as("schema validation errors: %s", errors).isEmpty();
		}
		return node;
	}

	@Test
	void shouldRecordBetCreatedMatchingTheSchema() throws Exception {
		try (var _ = TenantContextScope.open(schema)) {
			UUID callerId = UUID.randomUUID();
			var fixture = newCommand(callerId, null);

			var result = bets.create(fixture.command());

			List<byte[]> bodies = outboxBodies();
			assertThat(bodies).hasSize(1);
			JsonNode event = validateAgainstSchema(bodies.get(0), "/contracts/bet-created.schema.json");

			assertThat(event.get("eventType").asText()).isEqualTo("BetCreated");
			assertThat(event.get("schemaVersion").asInt()).isEqualTo(1);
			assertThat(event.get("tenantId").asText()).isEqualTo(tenantSlug);
			assertThat(event.get("userId").asText()).isEqualTo(callerId.toString());
			JsonNode payload = event.get("payload");
			assertThat(payload.get("betId").asText()).isEqualTo(result.bet().id().toString());
			assertThat(payload.get("status").asText()).isEqualTo("pending");
			assertThat(payload.get("tipsterId").isNull()).isTrue();
			assertThat(payload.get("tipsterName").isNull()).isTrue();
			assertThat(payload.get("team1Id").isNull()).isTrue();
			assertThat(payload.get("team1").isNull()).isTrue();
			assertThat(payload.get("team2Id").isNull()).isTrue();
			assertThat(payload.get("team2").isNull()).isTrue();
			assertThat(payload.get("bettingHouseName").asText()).isEqualTo(fixture.bettingHouseName());
			assertThat(payload.get("sportName").asText()).isEqualTo(fixture.sportName());
			assertThat(payload.get("leagueName").asText()).isEqualTo(fixture.leagueName());
			assertThat(payload.get("marketName").asText()).isEqualTo(fixture.marketName());
			assertThat(jdbcTemplate.queryForObject(
					"SELECT routing_key FROM public.outbox_event WHERE tenant_slug = ?", String.class, tenantSlug))
					.isEqualTo("bet.created");
		}
	}

	@Test
	void shouldRecordTeamIdsAndNamesWhenBetHasTeams() throws Exception {
		try (var _ = TenantContextScope.open(schema)) {
			var fixture = newCommandWithTeams(UUID.randomUUID());

			var result = bets.create(fixture.command());

			List<byte[]> bodies = outboxBodies();
			assertThat(bodies).hasSize(1);
			JsonNode event = validateAgainstSchema(bodies.get(0), "/contracts/bet-created.schema.json");
			JsonNode payload = event.get("payload");
			assertThat(payload.get("team1Id").asText()).isEqualTo(result.bet().firstSelection().team1Id().toString());
			assertThat(payload.get("team1").asText()).isEqualTo(fixture.team1Name());
			assertThat(payload.get("team2Id").asText()).isEqualTo(result.bet().firstSelection().team2Id().toString());
			assertThat(payload.get("team2").asText()).isEqualTo(fixture.team2Name());
		}
	}

	@Test
	void shouldRecordBetTypeAsLowercaseEnumValueMatchingTheSchema() throws Exception {
		try (var _ = TenantContextScope.open(schema)) {
			var fixture = newCommand(UUID.randomUUID(), null, BetType.PRE);

			bets.create(fixture.command());

			List<byte[]> bodies = outboxBodies();
			assertThat(bodies).hasSize(1);
			JsonNode event = validateAgainstSchema(bodies.get(0), "/contracts/bet-created.schema.json");

			assertThat(event.get("payload").get("betType").asText()).isEqualTo("pre");
		}
	}

	@Test
	void shouldRollBackTheBetAndTheOutboxRowTogetherWhenCreationFailsAfterTheEventIsRecorded() {
		try (var _ = TenantContextScope.open(schema)) {
			var fixture = newCommand(UUID.randomUUID(), null);
			doAnswer(invocation -> {
				invocation.callRealMethod();
				throw new IllegalStateException("failure after the outbox insert");
			}).when(outboxPublisher).publishCreated(any(), any());

			CreateBetCommand command = fixture.command();
			assertThatThrownBy(() -> bets.create(command)).isInstanceOf(IllegalStateException.class);

			assertThat(outboxBodies()).isEmpty();
			Integer storedBets = jdbcTemplate.queryForObject(
					"SELECT count(*) FROM \"" + schema.value() + "\".bet", Integer.class);
			assertThat(storedBets).isZero();
		}
	}

	@Test
	void shouldNotRecordAgainWhenIdempotencyKeyReplays() {
		try (var _ = TenantContextScope.open(schema)) {
			String idempotencyKey = "idem-" + UUID.randomUUID();
			var fixture = newCommand(UUID.randomUUID(), idempotencyKey);
			bets.create(fixture.command());
			assertThat(outboxBodies()).hasSize(1);

			bets.create(fixture.command());

			assertThat(outboxBodies()).hasSize(1);
		}
	}

	@Test
	void shouldRecordBetSettledMatchingTheSchema() throws Exception {
		try (var _ = TenantContextScope.open(schema)) {
			var fixture = newCommand(UUID.randomUUID(), null);
			var created = bets.create(fixture.command());
			UUID settledByUserId = UUID.randomUUID();

			bets.updateStatus(created.bet().id(), BetStatus.WON, settledByUserId);

			List<byte[]> bodies = outboxBodies();
			assertThat(bodies).hasSize(2);
			JsonNode event = validateAgainstSchema(bodies.get(1), "/contracts/bet-settled.schema.json");

			assertThat(event.get("eventType").asText()).isEqualTo("BetSettled");
			assertThat(event.get("userId").asText()).isEqualTo(settledByUserId.toString());
			JsonNode payload = event.get("payload");
			assertThat(payload.get("betId").asText()).isEqualTo(created.bet().id().toString());
			assertThat(payload.get("status").asText()).isEqualTo("won");
			assertThat(payload.get("profit").asDouble()).isEqualTo(50.0);
			assertThat(payload.get("team1Id").isNull()).isTrue();
			assertThat(payload.get("team1Name").isNull()).isTrue();
			assertThat(payload.get("bettingHouseName").asText()).isEqualTo(fixture.bettingHouseName());
			assertThat(payload.get("sportName").asText()).isEqualTo(fixture.sportName());
			assertThat(payload.get("leagueName").asText()).isEqualTo(fixture.leagueName());
			assertThat(payload.get("marketName").asText()).isEqualTo(fixture.marketName());
		}
	}

	@Test
	void shouldNotRecordBetSettledWhenTransitionIsInvalid() {
		try (var _ = TenantContextScope.open(schema)) {
			var created = bets.create(newCommand(UUID.randomUUID(), null).command());
			bets.updateStatus(created.bet().id(), BetStatus.WON, UUID.randomUUID());
			assertThat(outboxBodies()).hasSize(2);

			UUID betId = created.bet().id();
			UUID settledByUserId = UUID.randomUUID();
			assertThatThrownBy(() -> bets.updateStatus(betId, BetStatus.LOST, settledByUserId))
				.isInstanceOf(InvalidStatusTransitionException.class);

			assertThat(outboxBodies()).hasSize(2);
		}
	}
}
