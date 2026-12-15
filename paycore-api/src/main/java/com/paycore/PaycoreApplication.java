package com.paycore;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;

/**
 * Starts the PayCore API. Lives in the root package so that component scanning finds every feature package.
 */
// Merchants authenticate with API keys, so Spring must not create a default user and log its password
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class PaycoreApplication {

    public static void main(String[] args) {
        SpringApplication.run(PaycoreApplication.class, args);
    }
}
