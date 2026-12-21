package com.paycore.mockbank;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import java.util.UUID;

/**
 * A request to hold money on the customer's card or account.
 *
 * @param reference the caller's id for the payment, echoed in the bank's logs
 * @param simulate the result to produce; when absent, the bank picks one at random
 */
public record AuthorizationRequest(
        @NotNull UUID reference,
        @NotNull @Positive Long amountPaise,
        @NotNull @Pattern(regexp = AuthorizationRequest.CURRENCY_CODE) String currency,
        @NotBlank String method,
        SimulatedOutcome simulate) {

    /** Three capital letters, as in ISO 4217 codes such as INR. */
    static final String CURRENCY_CODE = "[A-Z]{3}";
}
