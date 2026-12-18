package com.paycore;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.paycore.merchant.AuthenticatedMerchant;
import com.paycore.merchant.MerchantService;
import com.paycore.merchant.SignUpRequest;
import com.paycore.merchant.SignUpResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Checks who may call the API and that each API key identifies its own merchant, using real stored keys.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({PostgresTestConfiguration.class, SecurityIntegrationTest.PrivateController.class})
class SecurityIntegrationTest {

    private static final String PRIVATE_PATH = "/test/private";

    private final MockMvc mockMvc;
    private final MerchantService merchantService;
    private final JdbcTemplate jdbcTemplate;

    @Autowired
    SecurityIntegrationTest(MockMvc mockMvc, MerchantService merchantService, JdbcTemplate jdbcTemplate) {
        this.mockMvc = mockMvc;
        this.merchantService = merchantService;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Test
    void requestWithoutApiKeyIsRejectedInErrorShape() throws Exception {
        mockMvc.perform(post(PRIVATE_PATH))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.requestId").isNotEmpty())
                .andExpect(jsonPath("$.timestamp").isNotEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {"Bearer pk_live_unknown", "Bearer ", "Bearer", "Basic cGF5OmNvcmU=", "pk_live_unknown"})
    void requestWithUnusableCredentialsIsRejected(String authorization) throws Exception {
        mockMvc.perform(post(PRIVATE_PATH).header(HttpHeaders.AUTHORIZATION, authorization))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void revokedApiKeyIsRejected() throws Exception {
        // Given
        SignUpResponse merchant = signUp("revoked@shop.in");
        jdbcTemplate.update("UPDATE api_keys SET status = 'REVOKED' WHERE merchant_id = ?", merchant.id());

        // When / Then
        mockMvc.perform(post(PRIVATE_PATH).header(HttpHeaders.AUTHORIZATION, bearer(merchant)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void eachApiKeyIdentifiesItsOwnMerchant() throws Exception {
        // Given
        SignUpResponse firstMerchant = signUp("first@shop.in");
        SignUpResponse secondMerchant = signUp("second@shop.in");

        // When / Then
        for (SignUpResponse merchant : new SignUpResponse[] {firstMerchant, secondMerchant}) {
            mockMvc.perform(post(PRIVATE_PATH).header(HttpHeaders.AUTHORIZATION, bearer(merchant)))
                    .andExpect(status().isOk())
                    .andExpect(content().string(merchant.id().toString()));
        }
    }

    @Test
    void authenticatedRequestCreatesNoSession() throws Exception {
        // Given
        SignUpResponse merchant = signUp("no-session@shop.in");

        // When
        MvcResult result = mockMvc.perform(post(PRIVATE_PATH).header(HttpHeaders.AUTHORIZATION, bearer(merchant)))
                .andReturn();

        // Then
        assertThat(result.getRequest().getSession(false)).isNull();
    }

    @Test
    void signUpAndHealthNeedNoApiKey() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk());
        // An empty body fails validation, which proves that the request got past security
        mockMvc.perform(post("/v1/merchants").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void unknownRouteIsRevealedOnlyToMerchants() throws Exception {
        // Given
        SignUpResponse merchant = signUp("unknown-route@shop.in");

        // When / Then
        mockMvc.perform(get("/logout"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/logout").header(HttpHeaders.AUTHORIZATION, bearer(merchant)))
                .andExpect(status().isNotFound());
    }

    @Test
    void rejectionIsJsonEvenWhenClientAcceptsOnlyText() throws Exception {
        mockMvc.perform(post(PRIVATE_PATH).accept(MediaType.TEXT_PLAIN))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON));
    }

    private SignUpResponse signUp(String email) {
        return merchantService.signUp(new SignUpRequest("Test Shop", email));
    }

    private static String bearer(SignUpResponse merchant) {
        return "Bearer " + merchant.apiKey();
    }

    /**
     * Stands in for the private endpoints that later features will add.
     */
    @RestController
    static class PrivateController {

        @PostMapping(PRIVATE_PATH)
        String returnMerchantId(@AuthenticationPrincipal AuthenticatedMerchant merchant) {
            return merchant.merchantId().toString();
        }
    }
}
