package com.paycore.common;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Sets the HTTP security rules for a stateless JSON API whose callers are servers, not browsers.
 */
@Configuration
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                // CSRF abuses cookies that browsers send automatically, and this API uses none
                .csrf(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                // Otherwise Spring claims /logout and redirects it to a login page that does not exist
                .logout(AbstractHttpConfigurer::disable)
                // Temporary: API key authentication arrives on Day 3
                .authorizeHttpRequests(requests -> requests.anyRequest().permitAll())
                .build();
    }
}
