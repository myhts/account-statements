package com.example.accounts.account;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

/** A 400: an upload's statement date is after today. */
class StatementDateAfterTodayException extends ErrorResponseException {

	StatementDateAfterTodayException(String detail) {
		super(HttpStatus.BAD_REQUEST, ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, detail), null);
	}

}
