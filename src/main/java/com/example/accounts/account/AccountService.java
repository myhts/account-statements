package com.example.accounts.account;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.example.accounts.provider.Provider;
import com.example.accounts.provider.ProviderRepository;
import com.example.accounts.statement.AccountStatus;
import com.example.accounts.statement.Readiness;
import com.example.accounts.statement.StatementRules;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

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

	/**
	 * All or nothing: every id is checked before the first save. Saved in request order, so
	 * the new accounts come at the end of the list in that order.
	 */
	@Transactional
	public AccountList add(List<Long> providerIds) {
		List<Long> listedTwice = providerIds.stream()
				.filter(id -> Collections.frequency(providerIds, id) > 1)
				.distinct()
				.toList();
		if (!listedTwice.isEmpty()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, listedTwice.size() == 1
					? "Provider id " + listedTwice.get(0) + " is listed more than once."
					: "Provider ids " + joined(listedTwice) + " are listed more than once.");
		}
		Map<Long, Provider> byId = providers.findAllById(providerIds).stream()
				.collect(Collectors.toMap(Provider::getId, Function.identity()));
		List<Long> unknown = providerIds.stream().filter(id -> !byId.containsKey(id)).toList();
		if (!unknown.isEmpty()) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND,
					(unknown.size() == 1 ? "No provider has id " : "No provider has ids ") + joined(unknown) + ".");
		}
		List<Account> alreadyAdded = accounts.findByProviderIdIn(providerIds);
		if (!alreadyAdded.isEmpty()) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Already added: " + alreadyAdded.stream()
					.map(account -> account.getProvider().getName() + " (id " + account.getProvider().getId() + ")")
					.collect(Collectors.joining(", ")) + ".");
		}
		providerIds.forEach(id -> accounts.save(new Account(byId.get(id), null)));
		return list();
	}

	/** The statement is part of the account, so it goes with it. */
	@Transactional
	public void remove(Long accountId) {
		accounts.delete(find(accountId));
	}

	@Transactional(readOnly = true)
	public List<ProviderView> providersNotYetAdded() {
		return accounts.findProvidersWithoutAccount().stream()
				.map(provider -> new ProviderView(provider.getId(), provider.getName()))
				.toList();
	}

	private Account find(Long accountId) {
		return accounts.findById(accountId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
				"No account has id " + accountId + "."));
	}

	private static String joined(List<Long> ids) {
		return ids.stream().map(String::valueOf).collect(Collectors.joining(", "));
	}

	private static AccountView toView(Account account, LocalDate today) {
		Statement statement = account.getStatement();
		LocalDate statementDate = statement == null ? null : statement.statementDate();
		return new AccountView(account.getId(), account.getProvider().getId(), account.getProvider().getName(),
				StatementRules.statusOn(statementDate, today), statement);
	}

}
