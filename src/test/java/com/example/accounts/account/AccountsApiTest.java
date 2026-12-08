package com.example.accounts.account;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.annotation.DirtiesContext.ClassMode;
import org.springframework.test.context.bean.override.convention.TestBean;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.client.RestTestClient;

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

}
