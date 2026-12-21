package com.paycore.payment.bank;

import jakarta.validation.constraints.NotNull;
import java.net.URI;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Where the bank is and how long to wait for it, read from the {@code paycore.bank} section of application.yml.
 *
 * @param connectTimeout how long to wait to open a connection to the bank
 * @param readTimeout how long to wait for the bank's answer once the request is sent
 */
@Validated
@ConfigurationProperties("paycore.bank")
public record BankClientProperties(@NotNull URI baseUrl, @NotNull Duration connectTimeout,
        @NotNull Duration readTimeout) {
}
