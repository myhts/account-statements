package com.example.accounts.account;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import com.example.accounts.provider.Provider;
import com.example.accounts.provider.ProviderRepository;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * The client's starting set, dated from the injected clock so the fresh list always
 * reads 2 of 4 ready. The database is in memory, so this runs on every start.
 */
@Component
class Seed implements ApplicationRunner {

	private static final List<String> PROVIDERS_NOT_YET_ADDED = List.of("AJ Bell", "Aviva",
			"Hargreaves Lansdown", "Legal & General", "Lloyds Bank", "Nationwide", "NatWest", "Santander");

	private final ProviderRepository providers;

	private final AccountRepository accounts;

	private final Clock clock;

	Seed(ProviderRepository providers, AccountRepository accounts, Clock clock) {
		this.providers = providers;
		this.accounts = accounts;
		this.clock = clock;
	}

	@Override
	@Transactional
	public void run(ApplicationArguments args) {
		LocalDate today = LocalDate.now(clock);
		add("Barclays", new Statement("barclays-statement.pdf", today.minusMonths(1)));
		add("HSBC", null);
		add("Vanguard", new Statement("vanguard-statement.pdf", today.minusMonths(4)));
		add("Fidelity", new Statement("fidelity-statement.pdf", today.minusWeeks(2)));
		PROVIDERS_NOT_YET_ADDED.forEach(name -> providers.save(new Provider(name)));
	}

	private void add(String providerName, Statement statement) {
		Provider provider = providers.save(new Provider(providerName));
		accounts.save(new Account(provider, statement));
	}

}
