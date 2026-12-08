package com.example.accounts.statement;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

class StatementRulesTest {

	@Test
	void statementDatedExactlyThreeMonthsAgoIsUploaded() {
		LocalDate today = LocalDate.of(2026, 6, 15);

		assertThat(StatementRules.statusOn(LocalDate.of(2026, 3, 15), today))
				.isEqualTo(StatementStatus.UPLOADED);
	}

	@Test
	void statementOneDayOlderThanThreeMonthsIsOutdated() {
		LocalDate today = LocalDate.of(2026, 6, 15);

		assertThat(StatementRules.statusOn(LocalDate.of(2026, 3, 14), today))
				.isEqualTo(StatementStatus.OUTDATED);
	}

	@Test
	void threeMonthsBackFromMonthEndIsLastDayOfFebruary() {
		LocalDate today = LocalDate.of(2026, 5, 31);

		assertThat(StatementRules.statusOn(LocalDate.of(2026, 2, 28), today))
				.isEqualTo(StatementStatus.UPLOADED);
	}

	@Test
	void noStatementIsMissing() {
		LocalDate today = LocalDate.of(2026, 6, 15);

		assertThat(StatementRules.statusOn(null, today)).isEqualTo(StatementStatus.MISSING);
	}

	@Test
	void emptySetCannotBeSubmittedAndHasNoBlockers() {
		Readiness readiness = StatementRules.readiness(List.of());

		assertThat(readiness).isEqualTo(new Readiness(0, 0, false, List.of()));
	}

	@Test
	void setWhereEveryAccountIsReadyCanBeSubmitted() {
		Readiness readiness = StatementRules.readiness(List.of(
				new AccountStatus("Barclays", StatementStatus.UPLOADED),
				new AccountStatus("Fidelity", StatementStatus.UPLOADED)));

		assertThat(readiness).isEqualTo(new Readiness(2, 2, true, List.of()));
	}

	@Test
	void setWithBlockersCannotBeSubmittedAndNamesEachBlockerInAccountOrder() {
		Readiness readiness = StatementRules.readiness(List.of(
				new AccountStatus("Barclays", StatementStatus.UPLOADED),
				new AccountStatus("HSBC", StatementStatus.MISSING),
				new AccountStatus("Vanguard", StatementStatus.OUTDATED),
				new AccountStatus("Fidelity", StatementStatus.UPLOADED)));

		assertThat(readiness).isEqualTo(new Readiness(2, 4, false, List.of(
				new Blocker("HSBC", StatementStatus.MISSING),
				new Blocker("Vanguard", StatementStatus.OUTDATED))));
		assertThat(readiness.blockers()).isUnmodifiable();
	}

}
