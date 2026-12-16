package com.paycore.merchant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.paycore.PostgresTestConfiguration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Checks merchant sign-up from the HTTP request down to the rows in a real Postgres. Tests share one database,
 * so each uses its own email.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestConfiguration.class)
class MerchantSignUpIntegrationTest {

    private static final int SIMULTANEOUS_SIGN_UPS = 8;

    private final MockMvc mockMvc;
    private final JdbcTemplate jdbcTemplate;

    @Autowired
    MerchantSignUpIntegrationTest(MockMvc mockMvc, JdbcTemplate jdbcTemplate) {
        this.mockMvc = mockMvc;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Test
    void signUpReturnsMerchantWithApiKey() throws Exception {
        signUp("Asha Stores", "returns-key@shop.in")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.name").value("Asha Stores"))
                .andExpect(jsonPath("$.email").value("returns-key@shop.in"))
                .andExpect(jsonPath("$.apiKey").isNotEmpty())
                .andExpect(jsonPath("$.createdAt").isNotEmpty());
    }

    @Test
    void signUpStoresOnlyHashAndPrefixOfApiKey() throws Exception {
        // When
        String response = signUp("Asha Stores", "stores-hash@shop.in").andReturn().getResponse().getContentAsString();

        // Then
        String apiKey = JsonPath.read(response, "$.apiKey");
        Map<String, Object> storedKey = findStoredKey("stores-hash@shop.in");
        assertThat(storedKey)
                .containsEntry("key_hash", ApiKeyHasher.hash(apiKey))
                .containsEntry("key_prefix", apiKey.substring(0, 12))
                .containsEntry("status", "ACTIVE")
                .doesNotContainValue(apiKey);
    }

    @Test
    void signUpFailsWhenEmailDiffersOnlyInCase() throws Exception {
        // Given
        signUp("First Shop", "same-email@shop.in").andExpect(status().isCreated());

        // When / Then
        signUp("Second Shop", "Same-Email@Shop.in")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(MerchantService.EMAIL_ALREADY_REGISTERED));
    }

    @Test
    void signUpFailsWhenFieldsAreInvalid() throws Exception {
        signUp(" ", "not-an-email")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.details[*].field").value(containsInAnyOrder("name", "email")));
    }

    @Test
    void onlyOneOfManySimultaneousSignUpsSucceeds() throws Exception {
        // Given
        Callable<Integer> signUpAttempt = () ->
                signUp("Busy Shop", "simultaneous@shop.in").andReturn().getResponse().getStatus();

        // When
        List<Integer> statuses = runSimultaneously(signUpAttempt);

        // Then
        assertThat(statuses).containsOnly(HttpStatus.CREATED.value(), HttpStatus.CONFLICT.value());
        assertThat(statuses).containsOnlyOnce(HttpStatus.CREATED.value());
    }

    private ResultActions signUp(String name, String email) throws Exception {
        String body = "{\"name\": \"%s\", \"email\": \"%s\"}".formatted(name, email);
        return mockMvc.perform(post("/v1/merchants").contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private Map<String, Object> findStoredKey(String email) {
        return jdbcTemplate.queryForMap(
                "SELECT k.* FROM api_keys k JOIN merchants m ON m.id = k.merchant_id WHERE m.email = ?", email);
    }

    private static List<Integer> runSimultaneously(Callable<Integer> attempt) throws Exception {
        List<Integer> results = new ArrayList<>();
        try (ExecutorService executor = Executors.newFixedThreadPool(SIMULTANEOUS_SIGN_UPS)) {
            for (Future<Integer> result
                    : executor.invokeAll(Collections.nCopies(SIMULTANEOUS_SIGN_UPS, attempt))) {
                results.add(result.get());
            }
        }
        return results;
    }
}
