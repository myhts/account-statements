package com.example.accounts.account;

import java.time.LocalDate;

import jakarta.persistence.Embeddable;

/**
 * The account's one statement. It has no table of its own because an upload replaces it;
 * Hibernate reads it back as {@code null} while both columns are empty.
 */
@Embeddable
public record Statement(String fileName, LocalDate statementDate) {
}
