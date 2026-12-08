package com.example.accounts.statement;

import java.time.LocalDate;
import java.util.Objects;

public final class StatementRules {

	private static final int MONTHS_A_STATEMENT_STAYS_CURRENT = 3;

	private StatementRules() {
	}

	/**
	 * Today is an argument, not a stored fact: the same statement turns Outdated on a
	 * later read with nothing written anywhere.
	 */
	public static StatementStatus statusOn(LocalDate statementDate, LocalDate today) {
		Objects.requireNonNull(today, "today");
		if (statementDate == null) {
			return StatementStatus.MISSING;
		}
		if (statementDate.isBefore(today.minusMonths(MONTHS_A_STATEMENT_STAYS_CURRENT))) {
			return StatementStatus.OUTDATED;
		}
		return StatementStatus.UPLOADED;
	}

}
