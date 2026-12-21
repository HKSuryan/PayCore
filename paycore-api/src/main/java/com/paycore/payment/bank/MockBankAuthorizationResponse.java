package com.paycore.payment.bank;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * The JSON the mock bank answers with. Unlike PayCore's own API, which rejects unknown fields, this ignores them:
 * a bank adding a field to its answer must not stop us from reading the decision.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
record MockBankAuthorizationResponse(Status status, String bankReference, String declineReason) {

    enum Status {
        APPROVED,
        DECLINED
    }
}
