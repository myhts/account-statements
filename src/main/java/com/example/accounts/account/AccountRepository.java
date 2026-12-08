package com.example.accounts.account;

import java.util.Collection;
import java.util.List;

import com.example.accounts.provider.Provider;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface AccountRepository extends JpaRepository<Account, Long> {

	/** Ids are IDENTITY, so id order is the order the accounts were added. */
	@Query("select a from Account a join fetch a.provider order by a.id")
	List<Account> findAllInOrderAdded();

	@Query("select a from Account a join fetch a.provider where a.provider.id in :providerIds order by a.id")
	List<Account> findByProviderIdIn(Collection<Long> providerIds);

	/** Case ignored, so Nationwide comes before NatWest as a person would expect. */
	@Query("""
			select p from Provider p
			where not exists (select a from Account a where a.provider = p)
			order by lower(p.name), p.id""")
	List<Provider> findProvidersWithoutAccount();

}
