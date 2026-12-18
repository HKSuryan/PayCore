package com.paycore;

import com.paycore.merchant.ApiKeyAuthFilter;
import com.paycore.merchant.ApiKeyAuthenticator;
import jakarta.servlet.DispatcherType;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * Sets the HTTP security rules for a stateless JSON API whose callers are servers, not browsers. Lives in the
 * root package because it connects features, which the common package must not depend on.
 */
@Configuration
public class SecurityConfig {

    private static final String SIGN_UP_PATH = "/v1/merchants";
    private static final String HEALTH_PATH = "/actuator/health";
    private static final String[] API_DOCS_PATHS = {"/v3/api-docs/**", "/swagger-ui.html", "/swagger-ui/**"};

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http, ApiKeyAuthenticator apiKeyAuthenticator,
            AuthenticationEntryPoint unauthorizedEntryPoint) throws Exception {
        disableBrowserFeatures(http);
        return http
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                // Must run before Spring labels callers without a merchant as anonymous
                .addFilterBefore(new ApiKeyAuthFilter(apiKeyAuthenticator), AnonymousAuthenticationFilter.class)
                .exceptionHandling(errors -> errors.authenticationEntryPoint(unauthorizedEntryPoint))
                .authorizeHttpRequests(requests -> requests
                        // Otherwise the server's internal error page answers 401 and hides the real status
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers(HttpMethod.POST, SIGN_UP_PATH).permitAll()
                        .requestMatchers(HttpMethod.GET, HEALTH_PATH).permitAll()
                        // Readers need the docs before they have a key; trying an endpoint still needs one
                        .requestMatchers(HttpMethod.GET, API_DOCS_PATHS).permitAll()
                        .anyRequest().authenticated())
                .build();
    }

    /**
     * Security rejects requests before they reach a controller, so its errors must be passed on to
     * GlobalExceptionHandler explicitly to get the ApiError shape.
     */
    @Bean
    public AuthenticationEntryPoint unauthorizedEntryPoint(
            @Qualifier("handlerExceptionResolver") HandlerExceptionResolver exceptionResolver) {
        return (request, response, exception) ->
                exceptionResolver.resolveException(request, response, null, exception);
    }

    private static void disableBrowserFeatures(HttpSecurity http) throws Exception {
        http
                // CSRF abuses cookies that browsers send automatically, and this API uses none
                .csrf(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                // Otherwise Spring claims /logout and redirects it to a login page that does not exist
                .logout(AbstractHttpConfigurer::disable);
    }
}
