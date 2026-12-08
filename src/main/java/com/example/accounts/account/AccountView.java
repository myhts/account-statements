package com.example.accounts.account;

import com.example.accounts.statement.StatementStatus;

public record AccountView(Long id, Long providerId, String providerName, StatementStatus status,
		Statement statement) {
}
