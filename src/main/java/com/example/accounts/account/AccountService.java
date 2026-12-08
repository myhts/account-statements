package com.example.accounts.account;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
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
		refuseRepeats(providerIds);
		Map<Long, Provider> byId = findProviders(providerIds);
		refuseAlreadyAdded(providerIds);
		providerIds.forEach(id -> accounts.save(new Account(byId.get(id), null)));
		return list();
	}

	/** Any date up to today is accepted; the rule then judges it, so an old one is Outdated. */
	@Transactional
	public AccountList upload(Long accountId, Statement statement) {
		LocalDate today = LocalDate.now(clock);
		if (statement.statementDate().isAfter(today)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"statementDate " + statement.statementDate() + " is after today, " + today + ".");
		}
		find(accountId).replaceStatement(statement);
		return list();
	}

	/** The statement is part of the account, so it goes with it. */
	@Transactional
	public void remove(Long accountId) {
		accounts.delete(find(accountId));
	}

	/** Checked, not stored: nothing about a submission is remembered for a later visit. */
	@Transactional(readOnly = true)
	public Submission submit() {
		AccountList list = list();
		if (!list.canSubmit()) {
			throw new SubmissionRefusedException(list.blockers());
		}
		return new Submission(Instant.now(clock));
	}

	@Transactional(readOnly = true)
	public List<ProviderView> providersNotYetAdded() {
		return accounts.findProvidersWithoutAccount().stream()
				.map(provider -> new ProviderView(provider.getId(), provider.getName()))
				.toList();
	}

	private Account find(Long accountId) {
		return accounts.findById(accountId).orElseThrow(() -> new AccountNotFoundException(
				"No account has id " + accountId + "."));
	}

	/** Each repeated id once, in the order it first appears. */
	private static void refuseRepeats(List<Long> providerIds) {
		Set<Long> seen = new HashSet<>();
		Set<Long> repeated = new HashSet<>();
		for (Long id : providerIds) {
			if (!seen.add(id)) {
				repeated.add(id);
			}
		}
		if (!repeated.isEmpty()) {
			List<Long> listedTwice = providerIds.stream().filter(repeated::contains).distinct().toList();
			throw new ProviderListedTwiceException("Provider " + idOrIds(listedTwice)
					+ (listedTwice.size() == 1 ? " is" : " are") + " listed more than once.");
		}
	}

	/** Every unknown id is named, not just the first. */
	private Map<Long, Provider> findProviders(List<Long> providerIds) {
		Map<Long, Provider> byId = providers.findAllById(providerIds).stream()
				.collect(Collectors.toMap(Provider::getId, Function.identity()));
		List<Long> unknown = providerIds.stream().filter(id -> !byId.containsKey(id)).toList();
		if (!unknown.isEmpty()) {
			throw new ProviderNotFoundException("No provider has " + idOrIds(unknown) + ".");
		}
		return byId;
	}

	private void refuseAlreadyAdded(List<Long> providerIds) {
		List<Account> alreadyAdded = accounts.findByProviderIdIn(providerIds);
		if (!alreadyAdded.isEmpty()) {
			throw new ProviderAlreadyAddedException("Already added: " + alreadyAdded.stream()
					.map(account -> account.getProvider().getName() + " (id " + account.getProvider().getId() + ")")
					.collect(Collectors.joining(", ")) + ".");
		}
	}

	/** "id 5" or "ids 5, 6". */
	private static String idOrIds(List<Long> ids) {
		return (ids.size() == 1 ? "id " : "ids ")
				+ ids.stream().map(String::valueOf).collect(Collectors.joining(", "));
	}

	private static AccountView toView(Account account, LocalDate today) {
		Statement statement = account.getStatement();
		LocalDate statementDate = statement == null ? null : statement.statementDate();
		return new AccountView(account.getId(), account.getProvider().getId(), account.getProvider().getName(),
				StatementRules.statusOn(statementDate, today), statement);
	}

}
