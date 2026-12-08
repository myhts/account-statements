package com.example.accounts.account;

import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

import com.example.accounts.statement.Blocker;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

/** A 422 whose body names each blocker, in the same shape as the list's {@code blockers}. */
class SubmissionRefusedException extends ErrorResponseException {

	SubmissionRefusedException(List<Blocker> blockers) {
		super(HttpStatus.UNPROCESSABLE_CONTENT, problem(blockers), null);
	}

	private static ProblemDetail problem(List<Blocker> blockers) {
		ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_CONTENT,
				blockers.isEmpty() ? "Add at least one provider to submit." : "Not ready to submit: "
						+ blockers.stream().map(SubmissionRefusedException::describe).collect(Collectors.joining(", "))
						+ ".");
		problem.setProperty("blockers", blockers);
		return problem;
	}

	/** "HSBC is Missing": the status as the screen labels it. */
	private static String describe(Blocker blocker) {
		String status = blocker.status().name();
		return blocker.providerName() + " is " + status.charAt(0) + status.substring(1).toLowerCase(Locale.ROOT);
	}

}
