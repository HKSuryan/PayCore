package com.paycore.mockbank;

/**
 * The bank's answer. An approval carries the bank's own reference for the payment; a decline carries a reason.
 */
public record AuthorizationResponse(AuthorizationStatus status, String bankReference, String declineReason) {

    static AuthorizationResponse approved(String bankReference) {
        return new AuthorizationResponse(AuthorizationStatus.APPROVED, bankReference, null);
    }

    static AuthorizationResponse declined(String declineReason) {
        return new AuthorizationResponse(AuthorizationStatus.DECLINED, null, declineReason);
    }
}
