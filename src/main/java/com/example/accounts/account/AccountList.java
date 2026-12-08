package com.example.accounts.account;

import java.util.List;

import com.example.accounts.statement.Blocker;

public record AccountList(List<AccountView> accounts, int ready, int total, boolean canSubmit,
		List<Blocker> blockers) {

	public AccountList {
		accounts = List.copyOf(accounts);
		blockers = List.copyOf(blockers);
	}

}
