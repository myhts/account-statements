package com.example.accounts;

import java.time.Clock;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class AccountStatementsApplication {

	public static void main(String[] args) {
		SpringApplication.run(AccountStatementsApplication.class, args);
	}

	/** "Today" is the server's date; tests replace this bean with a fixed clock. */
	@Bean
	Clock clock() {
		return Clock.systemDefaultZone();
	}

}
