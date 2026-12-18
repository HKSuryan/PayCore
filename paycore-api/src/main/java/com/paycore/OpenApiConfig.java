package com.paycore;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Describes the API for the generated documentation at /swagger-ui.html, including how to send an API key so
 * readers can try private endpoints from the page.
 */
@Configuration
public class OpenApiConfig {

    static final String API_KEY_SCHEME = "apiKey";

    @Bean
    public OpenAPI payCoreOpenApi() {
        SecurityScheme bearerApiKey = new SecurityScheme()
                .type(SecurityScheme.Type.HTTP)
                .scheme("bearer")
                .description("The API key returned by POST /v1/merchants, for example pk_live_...");
        return new OpenAPI()
                .info(new Info()
                        .title("PayCore API")
                        .version("v1")
                        .description("A mini payment gateway. Amounts are whole paise: 49900 means ₹499.00."))
                .components(new Components().addSecuritySchemes(API_KEY_SCHEME, bearerApiKey))
                // Every endpoint needs a key unless it opts out, which matches SecurityConfig
                .addSecurityItem(new SecurityRequirement().addList(API_KEY_SCHEME));
    }
}
