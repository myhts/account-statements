package com.example.accounts.account;

import java.util.List;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

public record NewAccounts(@NotEmpty List<@NotNull Long> providerIds) {
}
