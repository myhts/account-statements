package com.example.accounts.account;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class SubmissionController {

	private final AccountService service;

	SubmissionController(AccountService service) {
		this.service = service;
	}

	@PostMapping("/api/submission")
	Submission submit() {
		return service.submit();
	}

}
