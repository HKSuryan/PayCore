package com.paycore.payment.bank;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

/**
 * Creates the bank client from the settings in application.yml.
 */
@Configuration
@EnableConfigurationProperties(BankClientProperties.class)
public class BankClientConfiguration {

    /**
     * Uses Spring Boot's RestClient.Builder, which already has the application's JSON settings.
     */
    @Bean
    public BankClient bankClient(RestClient.Builder restClientBuilder, BankClientProperties properties) {
        return HttpBankClient.create(restClientBuilder, properties);
    }
}
