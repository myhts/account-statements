package com.example.accounts.account;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import org.assertj.core.api.InstanceOfAssertFactories;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.annotation.DirtiesContext.ClassMode;
import org.springframework.test.context.bean.override.convention.TestBean;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.test.web.servlet.client.RestTestClient.ResponseSpec;

@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@DirtiesContext(classMode = ClassMode.AFTER_EACH_TEST_METHOD)
class AccountsApiTest {

	@TestBean
	Clock clock;

	@Autowired
	RestTestClient client;

	/** Mid-month, so the seed's "one month", "four months" and "two weeks" land on plain dates. */
	static Clock clock() {
		return Clock.fixed(Instant.parse("2026-06-15T12:00:00Z"), ZoneOffset.UTC);
	}

	@Test
	void freshListReadsTwoOfFourReadyWithTheBlockersNamed() {
		client.get().uri("/api/accounts")
				.exchange()
				.expectStatus().isOk()
				.expectBody().json("""
						{
						  "accounts": [
						    {"id": 1, "providerId": 1, "providerName": "Barclays", "status": "UPLOADED",
						     "statement": {"fileName": "barclays-statement.pdf", "statementDate": "2026-05-15"}},
						    {"id": 2, "providerId": 2, "providerName": "HSBC", "status": "MISSING",
						     "statement": null},
						    {"id": 3, "providerId": 3, "providerName": "Vanguard", "status": "OUTDATED",
						     "statement": {"fileName": "vanguard-statement.pdf", "statementDate": "2026-02-15"}},
						    {"id": 4, "providerId": 4, "providerName": "Fidelity", "status": "UPLOADED",
						     "statement": {"fileName": "fidelity-statement.pdf", "statementDate": "2026-06-01"}}
						  ],
						  "ready": 2,
						  "total": 4,
						  "canSubmit": false,
						  "blockers": [
						    {"providerName": "HSBC", "status": "MISSING"},
						    {"providerName": "Vanguard", "status": "OUTDATED"}
						  ]
						}
						""", JsonCompareMode.STRICT);
	}

	@Test
	void providerListHoldsOnlyProvidersNotYetAddedByNameIgnoringCase() {
		client.get().uri("/api/providers")
				.exchange()
				.expectStatus().isOk()
				.expectBody().json("""
						[
						  {"id": 5, "name": "AJ Bell"},
						  {"id": 6, "name": "Aviva"},
						  {"id": 7, "name": "Hargreaves Lansdown"},
						  {"id": 8, "name": "Legal & General"},
						  {"id": 9, "name": "Lloyds Bank"},
						  {"id": 10, "name": "Nationwide"},
						  {"id": 11, "name": "NatWest"},
						  {"id": 12, "name": "Santander"}
						]
						""", JsonCompareMode.STRICT);
	}

	@Test
	void addingSeveralPutsThemAtTheEndAsMissingInRequestOrder() {
		add("""
				{"providerIds": [12, 5]}""")
				.expectStatus().isCreated()
				.expectBody().json("""
						{
						  "accounts": [
						    {"id": 1, "providerName": "Barclays"},
						    {"id": 2, "providerName": "HSBC"},
						    {"id": 3, "providerName": "Vanguard"},
						    {"id": 4, "providerName": "Fidelity"},
						    {"id": 5, "providerId": 12, "providerName": "Santander", "status": "MISSING", "statement": null},
						    {"id": 6, "providerId": 5, "providerName": "AJ Bell", "status": "MISSING", "statement": null}
						  ],
						  "ready": 2,
						  "total": 6,
						  "canSubmit": false
						}
						""");

		client.get().uri("/api/providers").exchange()
				.expectBody().jsonPath("$[*].name").value(names -> assertThat(names)
						.asInstanceOf(InstanceOfAssertFactories.LIST)
						.doesNotContain("Santander", "AJ Bell"));
	}

	private ResponseSpec add(String body) {
		return client.post().uri("/api/accounts")
				.contentType(MediaType.APPLICATION_JSON)
				.body(body)
				.exchange();
	}

}
