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
	 * Many-to-one is the real-world shape: one provider can have many accounts, such as
	 * two clients at the same bank, or one client's current and savings accounts there.
	 * <p>
	 * This app adds its own rule on top: one account per provider. So here a provider has
	 * no account (it is offered in the add panel) or one (it is in the list). Three places
	 * hold the rule: {@code AccountService.refuseAlreadyAdded} answers 409, the providers
	 * list leaves out providers that have an account
	 * ({@code AccountRepository.findProvidersWithoutAccount}), and {@code unique = true}
	 * below backs both. Lifting the rule means changing all three.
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
