package com.example.accounts.account;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.example.accounts.provider.Provider;
import com.example.accounts.provider.ProviderRepository;
import com.example.accounts.statement.AccountStatus;
import com.example.accounts.statement.Readiness;
import com.example.accounts.statement.StatementRules;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountService {

	private final AccountRepository accounts;

	private final ProviderRepository providers;

	private final Clock clock;

	AccountService(AccountRepository accounts, ProviderRepository providers, Clock clock) {
		this.accounts = accounts;
		this.providers = providers;
		this.clock = clock;
	}

	/** Every status is worked out on this read, from today's date; none is stored. */
	@Transactional(readOnly = true)
	public AccountList list() {
		LocalDate today = LocalDate.now(clock);
		List<AccountView> views = accounts.findAllInOrderAdded().stream()
				.map(account -> toView(account, today))
				.toList();
		Readiness readiness = StatementRules.readiness(views.stream()
				.map(view -> new AccountStatus(view.providerName(), view.status()))
				.toList());
		return new AccountList(views, readiness.ready(), readiness.total(), readiness.canSubmit(),
				readiness.blockers());
	}

	/** Saved in request order, so the new accounts come at the end of the list in that order. */
	@Transactional
	public AccountList add(List<Long> providerIds) {
		Map<Long, Provider> byId = providers.findAllById(providerIds).stream()
				.collect(Collectors.toMap(Provider::getId, Function.identity()));
		providerIds.forEach(id -> accounts.save(new Account(byId.get(id), null)));
		return list();
	}

	@Transactional(readOnly = true)
	public List<ProviderView> providersNotYetAdded() {
		return accounts.findProvidersWithoutAccount().stream()
				.map(provider -> new ProviderView(provider.getId(), provider.getName()))
				.toList();
	}

	private static AccountView toView(Account account, LocalDate today) {
		Statement statement = account.getStatement();
		LocalDate statementDate = statement == null ? null : statement.statementDate();
		return new AccountView(account.getId(), account.getProvider().getId(), account.getProvider().getName(),
				StatementRules.statusOn(statementDate, today), statement);
	}

}
