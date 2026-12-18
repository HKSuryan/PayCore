package com.paycore.merchant;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Optional;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.preauth.PreAuthenticatedAuthenticationToken;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Identifies the calling merchant from the request's API key. It never rejects a request itself: the rules in
 * SecurityConfig decide which routes need a merchant.
 *
 * <p>Deliberately not a {@code @Component}: Spring Boot would then also run it outside the security chain, where
 * the merchant it records is discarded.
 */
public class ApiKeyAuthFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";

    private final ApiKeyAuthenticator apiKeyAuthenticator;

    public ApiKeyAuthFilter(ApiKeyAuthenticator apiKeyAuthenticator) {
        this.apiKeyAuthenticator = apiKeyAuthenticator;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        extractApiKey(request)
                .flatMap(apiKeyAuthenticator::authenticate)
                .ifPresent(ApiKeyAuthFilter::recordAuthenticatedMerchant);
        filterChain.doFilter(request, response);
    }

    private static Optional<String> extractApiKey(HttpServletRequest request) {
        return Optional.ofNullable(request.getHeader(HttpHeaders.AUTHORIZATION))
                // The HTTP standard makes the scheme name case-insensitive
                .filter(header -> header.regionMatches(true, 0, BEARER_PREFIX, 0, BEARER_PREFIX.length()))
                .map(header -> header.substring(BEARER_PREFIX.length()));
    }

    private static void recordAuthenticatedMerchant(AuthenticatedMerchant merchant) {
        // The key has done its job, so it is not kept as the credentials
        PreAuthenticatedAuthenticationToken authentication =
                new PreAuthenticatedAuthenticationToken(merchant, null, List.of());
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
    }
}
