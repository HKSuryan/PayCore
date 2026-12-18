package com.paycore.merchant;

import java.util.UUID;

/**
 * The merchant making the current request. Controllers receive it through {@code @AuthenticationPrincipal} and
 * must use its id to scope every query.
 */
public record AuthenticatedMerchant(UUID merchantId) {
}
