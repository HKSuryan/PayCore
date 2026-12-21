package com.paycore.mockbank;

import jakarta.validation.Valid;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * Authorizes payments like a real bank would, but with the outcome chosen by the caller or at random.
 */
@RestController
public class AuthorizationController {

    static final String INSUFFICIENT_FUNDS = "INSUFFICIENT_FUNDS";
    private static final String BANK_REFERENCE_PREFIX = "bank_";

    private static final Logger log = LoggerFactory.getLogger(AuthorizationController.class);

    private final OutcomePicker outcomePicker;
    private final MockBankProperties properties;

    public AuthorizationController(OutcomePicker outcomePicker, MockBankProperties properties) {
        this.outcomePicker = outcomePicker;
        this.properties = properties;
    }

    @PostMapping("/authorizations")
    public AuthorizationResponse authorize(@Valid @RequestBody AuthorizationRequest request)
            throws InterruptedException {
        SimulatedOutcome outcome = outcomePicker.pick(request.simulate());
        log.info("Authorization requested reference={} amountPaise={} outcome={}",
                request.reference(), request.amountPaise(), outcome);
        return switch (outcome) {
            case SUCCESS -> AuthorizationResponse.approved(newBankReference());
            case DECLINE -> AuthorizationResponse.declined(INSUFFICIENT_FUNDS);
            case TIMEOUT -> approveTooLate();
        };
    }

    /**
     * Approves only after the caller has given up, like a real bank that is slow but still takes the money. The
     * caller cannot tell this apart from a bank that never answered, which is the hard case it must handle.
     */
    private AuthorizationResponse approveTooLate() throws InterruptedException {
        Thread.sleep(properties.hangDuration());
        return AuthorizationResponse.approved(newBankReference());
    }

    private static String newBankReference() {
        return BANK_REFERENCE_PREFIX + UUID.randomUUID();
    }
}
