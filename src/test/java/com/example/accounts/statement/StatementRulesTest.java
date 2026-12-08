package com.example.accounts.statement;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;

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

}
