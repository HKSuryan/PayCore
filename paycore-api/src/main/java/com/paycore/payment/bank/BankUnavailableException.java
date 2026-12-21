package com.paycore.payment.bank;

import com.paycore.common.ApiException;
import org.springframework.http.HttpStatus;

/**
 * The bank gave no usable answer: it timed out, failed, or replied with something we cannot read. Returned to the
 * client as 502, because the failure is in a system behind PayCore, not in the client's request.
 */
public class BankUnavailableException extends ApiException {

    static final String BANK_UNAVAILABLE = "BANK_UNAVAILABLE";

    public BankUnavailableException(Throwable cause) {
        super(HttpStatus.BAD_GATEWAY, BANK_UNAVAILABLE, "The bank did not give a usable answer in time", cause);
    }
}
