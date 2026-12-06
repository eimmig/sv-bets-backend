package com.stakevault.betting.bets.adapter.in.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;

import com.stakevault.betting.bets.domain.port.in.ProvisionTenantSchemaUseCase;
import com.stakevault.betting.bets.support.TenantSchemaIntegrationSupport;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class MarketsControllerIntegrationTest extends TenantSchemaIntegrationSupport {

	@LocalServerPort
	private int port;

	private final HttpClient httpClient = HttpClient.newHttpClient();

	MarketsControllerIntegrationTest(ProvisionTenantSchemaUseCase provisionTenantSchema, JdbcTemplate jdbcTemplate) {
		super(provisionTenantSchema, jdbcTemplate);
	}

	private HttpResponse<String> post(String body) throws Exception {
		HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/v1/markets"))
				.header("Content-Type", "application/json")
				.header("X-Tenant-Id", tenantSlug)
				.POST(HttpRequest.BodyPublishers.ofString(body))
				.build();
		return httpClient.send(request, HttpResponse.BodyHandlers.ofString());
	}

	@Test
	void shouldCreateMarket() throws Exception {
		HttpResponse<String> response = post("{\"name\":\"Over/Under\"}");

		assertThat(response.statusCode()).isEqualTo(201);
		assertThat(response.body()).contains("\"name\":\"Over/Under\"");
	}

	@Test
	void shouldReturn409OnDuplicateName() throws Exception {
		post("{\"name\":\"Handicap\"}");

		HttpResponse<String> response = post("{\"name\":\"Handicap\"}");

		assertThat(response.statusCode()).isEqualTo(409);
		assertThat(response.body()).contains("\"type\":\"https://docs/errors/market-already-registered\"");
	}

	@Test
	void shouldCreateMarketWithKind() throws Exception {
		HttpResponse<String> response = post("{\"name\":\"Total de gols\",\"kind\":\"total\"}");

		assertThat(response.statusCode()).isEqualTo(201);
		assertThat(response.body()).contains("\"kind\":\"total\"");
	}

	@Test
	void shouldDefaultKindToOther() throws Exception {
		HttpResponse<String> response = post("{\"name\":\"Escanteios\"}");

		assertThat(response.body()).contains("\"kind\":\"other\"");
	}

	@Test
	void shouldReturn400OnUnknownKind() throws Exception {
		HttpResponse<String> response = post("{\"name\":\"Gols\",\"kind\":\"spread\"}");

		assertThat(response.statusCode()).isEqualTo(400);
	}

	@Test
	void shouldListMarketsWithKind() throws Exception {
		post("{\"name\":\"Handicap asiatico\",\"kind\":\"handicap\"}");

		HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/v1/markets"))
				.header("X-Tenant-Id", tenantSlug)
				.GET()
				.build();
		HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

		assertThat(response.body()).contains("\"name\":\"Handicap asiatico\",\"kind\":\"handicap\"");
	}
}
