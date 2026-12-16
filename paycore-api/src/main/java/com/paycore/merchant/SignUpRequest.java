package com.paycore.merchant;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * What a business sends to become a merchant. The size limits match the database columns.
 */
public record SignUpRequest(
        @NotBlank @Size(max = SignUpRequest.MAX_NAME_LENGTH) String name,
        @NotBlank @Email @Size(max = SignUpRequest.MAX_EMAIL_LENGTH) String email) {

    static final int MAX_NAME_LENGTH = 120;
    static final int MAX_EMAIL_LENGTH = 160;
}
