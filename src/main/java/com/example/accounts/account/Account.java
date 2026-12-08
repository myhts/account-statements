package com.example.accounts.account;

import com.example.accounts.provider.Provider;

import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

@Entity
public class Account {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	/**
	 * Many-to-one: "one account per provider" is this client's rule, held by the unique
	 * column, not a fact about providers.
	 */
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "provider_id", nullable = false, unique = true)
	private Provider provider;

	@Embedded
	private Statement statement;

	protected Account() {
	}

	public Account(Provider provider, Statement statement) {
		this.provider = provider;
		this.statement = statement;
	}

	public Long getId() {
		return id;
	}

	public Provider getProvider() {
		return provider;
	}

	/** {@code null} until a statement is uploaded. */
	public Statement getStatement() {
		return statement;
	}

	/** An account has one statement, so an upload replaces whatever was there. */
	public void replaceStatement(Statement statement) {
		this.statement = statement;
	}

}
