package com.example.accounts.account;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import org.assertj.core.api.InstanceOfAssertFactories;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.http.HttpStatus;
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
						""")
				// The JSON compare above ignores array order; this checks it.
				.jsonPath("$.accounts[*].providerName")
				.isEqualTo(List.of("Barclays", "HSBC", "Vanguard", "Fidelity", "Santander", "AJ Bell"));

		client.get().uri("/api/providers").exchange()
				.expectBody().jsonPath("$[*].name").value(names -> assertThat(names)
						.asInstanceOf(InstanceOfAssertFactories.LIST)
						.doesNotContain("Santander", "AJ Bell"));
	}

	@Test
	void addingOneUnknownOrAlreadyAddedProviderAddsNothing() {
		add("""
				{"providerIds": [5, 2, 99]}""")
				.expectStatus().isNotFound()
				.expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON)
				.expectBody().jsonPath("$.detail").isEqualTo("No provider has id 99.");

		add("""
				{"providerIds": [5, 2, 3]}""")
				.expectStatus().isEqualTo(HttpStatus.CONFLICT)
				.expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON)
				.expectBody().jsonPath("$.detail")
				.isEqualTo("Already added: HSBC (id 2), Vanguard (id 3).");

		assertNothingAdded();
	}

	@Test
	void addRefusesNoIdsANullIdAndTheSameProviderTwice() {
		add("{}").expectStatus().isBadRequest()
				.expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON)
				.expectBody().jsonPath("$.detail").isEqualTo("providerIds must not be empty");
		add("""
				{"providerIds": []}""").expectStatus().isBadRequest()
				.expectBody().jsonPath("$.detail").isEqualTo("providerIds must not be empty");
		add("""
				{"providerIds": [5, null]}""").expectStatus().isBadRequest()
				.expectBody().jsonPath("$.detail").isEqualTo("providerIds[1] must not be null");
		add("""
				{"providerIds": [5, "six"]}""").expectStatus().isBadRequest()
				.expectBody().jsonPath("$.detail").isEqualTo("providerIds[1] cannot be read.");
		add("""
				{"providerIds": [5, 6, 5]}""").expectStatus().isBadRequest()
				.expectBody().jsonPath("$.detail").isEqualTo("Provider id 5 is listed more than once.");

		assertNothingAdded();
	}

	@Test
	void removingAnAccountTakesItsStatementAndLetsTheProviderBeAddedAgain() {
		client.delete().uri("/api/accounts/1").exchange()
				.expectStatus().isNoContent();

		client.get().uri("/api/accounts").exchange()
				.expectBody()
				.jsonPath("$.accounts[*].providerName").isEqualTo(List.of("HSBC", "Vanguard", "Fidelity"))
				.jsonPath("$.ready").isEqualTo(1)
				.jsonPath("$.total").isEqualTo(3);
		client.get().uri("/api/providers").exchange()
				.expectBody().jsonPath("$[0]").isEqualTo(Map.of("id", 5, "name", "AJ Bell"))
				.jsonPath("$[2]").isEqualTo(Map.of("id", 1, "name", "Barclays"));

		add("""
				{"providerIds": [1]}""")
				.expectStatus().isCreated()
				.expectBody()
				.jsonPath("$.accounts[3].providerName").isEqualTo("Barclays")
				.jsonPath("$.accounts[3].status").isEqualTo("MISSING")
				.jsonPath("$.accounts[3].statement").isEqualTo(null);
	}

	@Test
	void removingAnUnknownAccountIsNotFound() {
		client.delete().uri("/api/accounts/99").exchange()
				.expectStatus().isNotFound()
				.expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON)
				.expectBody().jsonPath("$.detail").isEqualTo("No account has id 99.");
	}

	@Test
	void uploadingOnAMissingAccountMakesItUploadedAndTheCountGoesUp() {
		upload(2, """
				{"fileName": "hsbc-statement.pdf", "statementDate": "2026-06-10"}""")
				.expectStatus().isOk()
				.expectBody()
				.jsonPath("$.accounts[1].status").isEqualTo("UPLOADED")
				.jsonPath("$.accounts[1].statement")
				.isEqualTo(Map.of("fileName", "hsbc-statement.pdf", "statementDate", "2026-06-10"))
				.jsonPath("$.ready").isEqualTo(3)
				.jsonPath("$.blockers").isEqualTo(List.of(Map.of("providerName", "Vanguard", "status", "OUTDATED")));

		upload(99, """
				{"fileName": "hsbc-statement.pdf", "statementDate": "2026-06-10"}""")
				.expectStatus().isNotFound()
				.expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON)
				.expectBody().jsonPath("$.detail").isEqualTo("No account has id 99.");
	}

	@Test
	void replacingAGoodStatementWithAnOldOneIsAcceptedAndOutdated() {
		upload(1, """
				{"fileName": "barclays-january.pdf", "statementDate": "2026-01-10"}""")
				.expectStatus().isOk()
				.expectBody()
				.jsonPath("$.accounts[0].status").isEqualTo("OUTDATED")
				.jsonPath("$.accounts[0].statement.fileName").isEqualTo("barclays-january.pdf")
				.jsonPath("$.ready").isEqualTo(1);
	}

	@Test
	void statementDateAfterTodayIsRefusedAndTodayIsAllowed() {
		upload(2, """
				{"fileName": "hsbc-statement.pdf", "statementDate": "2026-06-16"}""")
				.expectStatus().isBadRequest()
				.expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON)
				.expectBody().jsonPath("$.detail")
				.isEqualTo("statementDate 2026-06-16 is after today, 2026-06-15.");
		assertHsbcStillMissing();

		upload(2, """
				{"fileName": "hsbc-statement.pdf", "statementDate": "2026-06-15"}""")
				.expectStatus().isOk()
				.expectBody().jsonPath("$.accounts[1].status").isEqualTo("UPLOADED");
	}

	@Test
	void uploadRefusesABlankFileNameAndAMissingOrUnreadableDate() {
		upload(2, """
				{"fileName": "  ", "statementDate": "2026-06-10"}""")
				.expectStatus().isBadRequest()
				.expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON)
				.expectBody().jsonPath("$.detail").isEqualTo("fileName must not be blank");
		upload(2, """
				{"fileName": "hsbc-statement.pdf"}""")
				.expectStatus().isBadRequest()
				.expectBody().jsonPath("$.detail").isEqualTo("statementDate must not be null");
		upload(2, """
				{"fileName": "hsbc-statement.pdf", "statementDate": "2026-13-45"}""")
				.expectStatus().isBadRequest()
				.expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON)
				.expectBody().jsonPath("$.detail").isEqualTo("statementDate cannot be read.");

		assertHsbcStillMissing();
	}

	@Test
	void incompleteSetIsRefusedNamingEachBlocker() {
		submit()
				.expectStatus().isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
				.expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON)
				.expectBody().json("""
						{
						  "status": 422,
						  "detail": "Not ready to submit: HSBC is Missing, Vanguard is Outdated.",
						  "blockers": [
						    {"providerName": "HSBC", "status": "MISSING"},
						    {"providerName": "Vanguard", "status": "OUTDATED"}
						  ]
						}
						""");
	}

	@Test
	void setWithNoAccountsIsRefusedWithNoBlockers() {
		for (long id = 1; id <= 4; id++) {
			client.delete().uri("/api/accounts/{id}", id).exchange().expectStatus().isNoContent();
		}

		submit()
				.expectStatus().isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
				.expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON)
				.expectBody().json("""
						{"detail": "Add at least one provider to submit.", "blockers": []}
						""");
	}

	@Test
	void setWhereEveryAccountIsReadyIsSubmittedWithTheTime() {
		upload(2, """
				{"fileName": "hsbc-statement.pdf", "statementDate": "2026-06-10"}""")
				.expectStatus().isOk();
		upload(3, """
				{"fileName": "vanguard-statement.pdf", "statementDate": "2026-06-01"}""")
				.expectStatus().isOk();

		submit()
				.expectStatus().isOk()
				.expectBody().json("""
						{"submittedAt": "2026-06-15T12:00:00Z"}
						""", JsonCompareMode.STRICT);
	}

	private ResponseSpec submit() {
		return client.post().uri("/api/submission").exchange();
	}

	private void assertHsbcStillMissing() {
		client.get().uri("/api/accounts").exchange()
				.expectBody().jsonPath("$.accounts[1].status").isEqualTo("MISSING");
	}

	private void assertNothingAdded() {
		client.get().uri("/api/accounts").exchange()
				.expectBody().jsonPath("$.total").isEqualTo(4);
	}

	private ResponseSpec add(String body) {
		return client.post().uri("/api/accounts")
				.contentType(MediaType.APPLICATION_JSON)
				.body(body)
				.exchange();
	}

	private ResponseSpec upload(long accountId, String body) {
		return client.put().uri("/api/accounts/{id}/statement", accountId)
				.contentType(MediaType.APPLICATION_JSON)
				.body(body)
				.exchange();
	}

}
