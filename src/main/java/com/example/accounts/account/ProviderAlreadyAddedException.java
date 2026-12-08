package com.example.accounts.account;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

/** A 409: an add names a provider that already has an account. */
class ProviderAlreadyAddedException extends ErrorResponseException {

	ProviderAlreadyAddedException(String detail) {
		super(HttpStatus.CONFLICT, ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, detail), null);
	}

}
