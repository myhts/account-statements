package com.example.accounts.statement;

import java.util.List;

public record Readiness(int ready, int total, boolean canSubmit, List<Blocker> blockers) {

	public Readiness {
		blockers = List.copyOf(blockers);
	}

}
