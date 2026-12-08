package com.example.accounts.account;

import java.time.LocalDate;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * No {@code @PastOrPresent} on the date: it reads the real clock, so the service checks it
 * against the injected one instead.
 */
public record NewStatement(@NotBlank String fileName, @NotNull LocalDate statementDate) {
}
