package com.example.accounts.account;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Lives with accounts because the list is "providers without an account". */
@RestController
@RequestMapping("/api/providers")
class ProviderController {

	private final AccountService service;

	ProviderController(AccountService service) {
		this.service = service;
	}

	/** No search text: the add panel narrows the names in the browser. */
	@GetMapping
	List<ProviderView> providersNotYetAdded() {
		return service.providersNotYetAdded();
	}

}
