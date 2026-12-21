package com.paycore.mockbank;

import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Settings for the mock bank, read from the {@code mock-bank} section of application.yml.
 *
 * @param hangDuration how long a TIMEOUT authorization waits before answering
 */
@Validated
@ConfigurationProperties("mock-bank")
public record MockBankProperties(@NotNull Duration hangDuration) {
}
