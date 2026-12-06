package com.stakevault.betting.bets.adapter.in.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;

import com.stakevault.betting.bets.domain.port.in.ProvisionTenantSchemaUseCase;
import com.stakevault.betting.bets.support.TenantSchemaIntegrationSupport;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
		properties = "bets.multiple-selections.enabled=true")
class BetSelectionsControllerIntegrationTest extends TenantSchemaIntegrationSupport {

	@LocalServerPort
	private int port;

	private final HttpClient httpClient = HttpClient.newHttpClient();
	private final JsonMapper json = JsonMapper.builder().build();

	BetSelectionsControllerIntegrationTest(ProvisionTenantSchemaUseCase provisionTenantSchema,
			JdbcTemplate jdbcTemplate) {
		super(provisionTenantSchema, jdbcTemplate);
	}

	private HttpResponse<String> send(String method, String path, String body) throws Exception {
		HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
				.header("Content-Type", "application/json")
				.header("X-Tenant-Id", tenantSlug)
				.header("X-User-Id", UUID.randomUUID().toString())
				.method(method, body == null ? HttpRequest.BodyPublishers.noBody()
						: HttpRequest.BodyPublishers.ofString(body));
		return httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString());
	}

	private String idOf(HttpResponse<String> response) {
		return json.readTree(response.body()).get("id").asString();
	}

	private String catalog(String path, String body) throws Exception {
		return idOf(send("POST", path, body));
	}

	private String sport() throws Exception {
		return catalog("/api/v1/sports", "{\"name\":\"Sport-" + UUID.randomUUID() + "\"}");
	}

	private String league() throws Exception {
		return catalog("/api/v1/leagues", "{\"name\":\"League-" + UUID.randomUUID() + "\"}");
	}

	private String market(String kind) throws Exception {
		return catalog("/api/v1/markets", "{\"name\":\"Market-" + UUID.randomUUID() + "\",\"kind\":\"" + kind + "\"}");
	}

	private String house() throws Exception {
		return catalog("/api/v1/betting-houses",
				"{\"name\":\"House-" + UUID.randomUUID() + "\",\"initialBalance\":0}");
	}

	private static String selection(String sportId, String leagueId, String marketId, String pick, String line,
			String odd) {
		return "{\"sportId\":\"" + sportId + "\",\"leagueId\":\"" + leagueId + "\",\"marketId\":\"" + marketId + "\""
				+ (pick != null ? ",\"pick\":\"" + pick + "\"" : "") + (line != null ? ",\"line\":" + line : "")
				+ (odd != null ? ",\"odd\":" + odd : "") + "}";
	}

	private static String ticket(String houseId, String... selections) {
		return "{\"bettingHouseId\":\"" + houseId + "\",\"stake\":100,\"odd\":3.5,"
				+ "\"betDate\":\"2026-09-05T12:00:00Z\",\"selections\":[" + String.join(",", selections) + "]}";
	}

	private JsonNode body(HttpResponse<String> response) {
		return json.readTree(response.body());
	}

	@Test
	void shouldTurnTheOldFlatFormatIntoOneSelection() throws Exception {
		String sportId = sport();
		String leagueId = league();
		String marketId = market("other");
		String body = "{\"bettingHouseId\":\"" + house() + "\",\"sportId\":\"" + sportId + "\",\"leagueId\":\""
				+ leagueId + "\",\"marketId\":\"" + marketId + "\",\"playType\":\"Simples\",\"stake\":100,"
				+ "\"odd\":1.8,\"betDate\":\"2026-09-05T12:00:00Z\"}";

		HttpResponse<String> response = send("POST", "/api/v1/bets", body);

		assertThat(response.statusCode()).isEqualTo(201);
		JsonNode bet = body(response);
		assertThat(bet.get("playType").asString()).isEqualTo("single");
		assertThat(bet.get("sportId").asString()).isEqualTo(sportId);
		assertThat(bet.get("marketId").asString()).isEqualTo(marketId);
		assertThat(bet.get("selections")).hasSize(1);
		JsonNode selection = bet.get("selections").get(0);
		assertThat(selection.get("position").asInt()).isEqualTo(1);
		assertThat(selection.get("sportId").asString()).isEqualTo(sportId);
		assertThat(selection.get("leagueId").asString()).isEqualTo(leagueId);
		assertThat(selection.get("status").asString()).isEqualTo("pending");
	}

	@Test
	void shouldRegisterAMultipleAcrossDifferentSportsWithPickAndLine() throws Exception {
		String football = sport();
		String basketball = sport();
		String totals = market("total");
		String result = market("result");
		String body = ticket(house(), selection(football, league(), totals, "over", "2.5", "1.9"),
				selection(basketball, league(), result, "home", null, null));

		HttpResponse<String> response = send("POST", "/api/v1/bets", body);

		assertThat(response.statusCode()).isEqualTo(201);
		JsonNode bet = body(response);
		assertThat(bet.get("playType").asString()).isEqualTo("multiple");
		assertThat(bet.get("sportId").isNull()).isTrue();
		JsonNode selections = bet.get("selections");
		assertThat(selections).hasSize(2);
		assertThat(selections.get(0).get("position").asInt()).isEqualTo(1);
		assertThat(selections.get(0).get("sportId").asString()).isEqualTo(football);
		assertThat(selections.get(0).get("pick").asString()).isEqualTo("over");
		assertThat(selections.get(0).get("line").decimalValue()).isEqualByComparingTo("2.5");
		assertThat(selections.get(0).get("odd").decimalValue()).isEqualByComparingTo("1.9");
		assertThat(selections.get(1).get("sportId").asString()).isEqualTo(basketball);
		assertThat(selections.get(1).get("pick").asString()).isEqualTo("home");
		assertThat(selections.get(1).get("odd").isNull()).isTrue();

		JsonNode fetched = body(send("GET", "/api/v1/bets/" + bet.get("id").asString(), null));
		assertThat(fetched.get("selections")).hasSize(2);
		assertThat(fetched.get("selections").get(1).get("sportId").asString()).isEqualTo(basketball);
	}

	@Test
	void shouldReturn400WhenTheOldFieldsAndSelectionsComeTogether() throws Exception {
		String sportId = sport();
		String body = "{\"bettingHouseId\":\"" + house() + "\",\"sportId\":\"" + sportId + "\",\"stake\":100,"
				+ "\"odd\":1.8,\"betDate\":\"2026-09-05T12:00:00Z\",\"selections\":["
				+ selection(sportId, league(), market("other"), null, null, null) + "]}";

		HttpResponse<String> response = send("POST", "/api/v1/bets", body);

		assertThat(response.statusCode()).isEqualTo(400);
	}

	@Test
	void shouldReturn400WhenNeitherSelectionsNorTheOldFieldsAreSent() throws Exception {
		String body = "{\"bettingHouseId\":\"" + house() + "\",\"stake\":100,\"odd\":1.8,"
				+ "\"betDate\":\"2026-09-05T12:00:00Z\"}";

		HttpResponse<String> response = send("POST", "/api/v1/bets", body);

		assertThat(response.statusCode()).isEqualTo(400);
	}

	@Test
	void shouldReturn422WhenThePickDoesNotFitTheMarketKind() throws Exception {
		String body = ticket(house(), selection(sport(), league(), market("result"), "over", null, null));

		HttpResponse<String> response = send("POST", "/api/v1/bets", body);

		assertThat(response.statusCode()).isEqualTo(422);
		assertThat(response.body()).contains("invalid-pick");
	}

	@Test
	void shouldReturn422WhenAnOtherPickHasNoText() throws Exception {
		String body = ticket(house(), selection(sport(), league(), market("other"), "other", null, null));

		HttpResponse<String> response = send("POST", "/api/v1/bets", body);

		assertThat(response.statusCode()).isEqualTo(422);
		assertThat(response.body()).contains("invalid-pick");
	}

	@Test
	void shouldReturn422WhenATotalOrHandicapPickHasNoLine() throws Exception {
		String totalBody = ticket(house(), selection(sport(), league(), market("total"), "under", null, null));
		String handicapBody = ticket(house(), selection(sport(), league(), market("handicap"), "away", null, null));

		HttpResponse<String> total = send("POST", "/api/v1/bets", totalBody);
		HttpResponse<String> handicap = send("POST", "/api/v1/bets", handicapBody);

		assertThat(total.statusCode()).isEqualTo(422);
		assertThat(total.body()).contains("invalid-line");
		assertThat(handicap.statusCode()).isEqualTo(422);
		assertThat(handicap.body()).contains("invalid-line");
	}

	@Test
	void shouldReturn422WhenAResultMarketCarriesALine() throws Exception {
		String body = ticket(house(), selection(sport(), league(), market("result"), "draw", "1.5", null));

		HttpResponse<String> response = send("POST", "/api/v1/bets", body);

		assertThat(response.statusCode()).isEqualTo(422);
		assertThat(response.body()).contains("invalid-line");
	}

	@Test
	void shouldReturn422WhenASelectionOddIsNotAboveOne() throws Exception {
		String body = ticket(house(), selection(sport(), league(), market("other"), null, null, "1.0"));

		HttpResponse<String> response = send("POST", "/api/v1/bets", body);

		assertThat(response.statusCode()).isEqualTo(422);
		assertThat(response.body()).contains("invalid-odd");
	}

	@Test
	void shouldReturn404WhenASelectionMarketDoesNotExist() throws Exception {
		String body = ticket(house(), selection(sport(), league(), UUID.randomUUID().toString(), null, null, null));

		HttpResponse<String> response = send("POST", "/api/v1/bets", body);

		assertThat(response.statusCode()).isEqualTo(404);
	}

	@Test
	void shouldReplaceTheSelectionsOnUpdate() throws Exception {
		String houseId = house();
		String sportId = sport();
		String leagueId = league();
		String marketId = market("other");
		String id = idOf(send("POST", "/api/v1/bets", ticket(houseId,
				selection(sportId, leagueId, marketId, null, null, null),
				selection(sport(), league(), market("other"), null, null, null))));
		String update = "{\"bettingHouseId\":\"" + houseId + "\",\"stake\":100,\"odd\":1.5,"
				+ "\"betDate\":\"2026-09-05T12:00:00Z\",\"status\":\"pending\",\"selections\":["
				+ selection(sportId, leagueId, marketId, null, null, null) + "]}";

		HttpResponse<String> response = send("PUT", "/api/v1/bets/" + id, update);

		assertThat(response.statusCode()).isEqualTo(200);
		JsonNode fetched = body(send("GET", "/api/v1/bets/" + id, null));
		assertThat(fetched.get("playType").asString()).isEqualTo("single");
		assertThat(fetched.get("selections")).hasSize(1);
		assertThat(fetched.get("sportId").asString()).isEqualTo(sportId);
	}

	@Test
	void shouldKeepPickLineAndOddWhenTheOldFlatFormatEditsASingle() throws Exception {
		String houseId = house();
		String sportId = sport();
		String leagueId = league();
		String marketId = market("total");
		String id = idOf(send("POST", "/api/v1/bets",
				ticket(houseId, selection(sportId, leagueId, marketId, "over", "2.5", "1.9"))));
		String flatUpdate = "{\"bettingHouseId\":\"" + houseId + "\",\"sportId\":\"" + sportId + "\",\"leagueId\":\""
				+ leagueId + "\",\"marketId\":\"" + marketId + "\",\"stake\":150,\"odd\":1.9,"
				+ "\"betDate\":\"2026-09-05T12:00:00Z\",\"status\":\"pending\"}";

		HttpResponse<String> response = send("PUT", "/api/v1/bets/" + id, flatUpdate);

		assertThat(response.statusCode()).isEqualTo(200);
		JsonNode selection = body(send("GET", "/api/v1/bets/" + id, null)).get("selections").get(0);
		assertThat(selection.get("pick").asString()).isEqualTo("over");
		assertThat(selection.get("line").decimalValue()).isEqualByComparingTo("2.5");
		assertThat(selection.get("odd").decimalValue()).isEqualByComparingTo("1.9");
	}

	@Test
	void shouldReturn422WhenTheOldFlatFormatEditsAMultiple() throws Exception {
		String houseId = house();
		String sportId = sport();
		String leagueId = league();
		String marketId = market("other");
		String id = idOf(send("POST", "/api/v1/bets", ticket(houseId,
				selection(sportId, leagueId, marketId, null, null, null),
				selection(sport(), league(), market("other"), null, null, null))));
		String flatUpdate = "{\"bettingHouseId\":\"" + houseId + "\",\"sportId\":\"" + sportId + "\",\"leagueId\":\""
				+ leagueId + "\",\"marketId\":\"" + marketId + "\",\"stake\":150,\"odd\":3.5,"
				+ "\"betDate\":\"2026-09-05T12:00:00Z\",\"status\":\"pending\"}";

		HttpResponse<String> response = send("PUT", "/api/v1/bets/" + id, flatUpdate);

		assertThat(response.statusCode()).isEqualTo(422);
		assertThat(response.body()).contains("selections-required");
		assertThat(body(send("GET", "/api/v1/bets/" + id, null)).get("selections")).hasSize(2);
	}

	@Test
	void shouldReturn400WhenASelectionOddHasMoreThanTwoDecimals() throws Exception {
		String body = ticket(house(), selection(sport(), league(), market("other"), null, null, "1.004"));

		HttpResponse<String> response = send("POST", "/api/v1/bets", body);

		assertThat(response.statusCode()).isEqualTo(400);
	}

	@Test
	void shouldFindAMultipleByTheSportOfAnyLeg() throws Exception {
		String houseId = house();
		String secondLegSport = sport();
		String id = idOf(send("POST", "/api/v1/bets", ticket(houseId,
				selection(sport(), league(), market("other"), null, null, null),
				selection(secondLegSport, league(), market("other"), null, null, null))));

		HttpResponse<String> response = send("GET", "/api/v1/bets?sportId=" + secondLegSport, null);

		assertThat(response.statusCode()).isEqualTo(200);
		JsonNode content = body(response).get("content");
		assertThat(content).hasSize(1);
		assertThat(content.get(0).get("id").asString()).isEqualTo(id);
		assertThat(content.get(0).get("selections")).hasSize(2);
	}

	@Test
	void shouldCopyTheStatusToTheSelectionWhenSettlingASingle() throws Exception {
		String id = idOf(send("POST", "/api/v1/bets",
				ticket(house(), selection(sport(), league(), market("other"), null, null, null))));

		HttpResponse<String> response = send("PATCH", "/api/v1/bets/" + id + "/status", "{\"status\":\"won\"}");

		assertThat(response.statusCode()).isEqualTo(200);
		JsonNode fetched = body(send("GET", "/api/v1/bets/" + id, null));
		assertThat(fetched.get("selections").get(0).get("status").asString()).isEqualTo("won");
	}
}
