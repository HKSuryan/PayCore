package com.paycore.merchant;

import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * HTTP endpoints for merchant accounts.
 */
@RestController
@RequestMapping("/v1/merchants")
public class MerchantController {

    private final MerchantService merchantService;

    public MerchantController(MerchantService merchantService) {
        this.merchantService = merchantService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    // Empty: signing up is how a merchant gets its first key, so the docs must not ask for one
    @SecurityRequirements
    public SignUpResponse signUp(@Valid @RequestBody SignUpRequest request) {
        return merchantService.signUp(request);
    }
}
