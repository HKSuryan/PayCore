package com.paycore.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.paycore.PostgresTestConfiguration;
import com.paycore.merchant.MerchantService;
import com.paycore.merchant.SignUpRequest;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Checks creating and reading orders through the API, including that merchants only ever see their own orders.
 * Tests share one database, so each signs up its own merchants.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestConfiguration.class)
class OrderIntegrationTest {

    private static final String ORDERS_PATH = "/v1/orders";

    private final MockMvc mockMvc;
    private final MerchantService merchantService;

    @Autowired
    OrderIntegrationTest(MockMvc mockMvc, MerchantService merchantService) {
        this.mockMvc = mockMvc;
        this.merchantService = merchantService;
    }

    @Test
    void createOrderReturnsUnpaidOrderAndItsLocation() throws Exception {
        // Given
        String apiKey = signUpMerchant();

        // When
        ResultActions result = createOrder(apiKey, "{\"amountPaise\": 49900, \"receipt\": \"rcpt-1\"}");

        // Then
        String orderId = JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id");
        result.andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, ORDERS_PATH + "/" + orderId))
                .andExpect(jsonPath("$.amountPaise").value(49900))
                .andExpect(jsonPath("$.currency").value("INR"))
                .andExpect(jsonPath("$.receipt").value("rcpt-1"))
                .andExpect(jsonPath("$.status").value("CREATED"));
    }

    @Test
    void getOrderReturnsWhatWasCreated() throws Exception {
        // Given
        String apiKey = signUpMerchant();
        String created = createOrder(apiKey, "{\"amountPaise\": 100}").andReturn().getResponse().getContentAsString();

        // When
        String fetched = getOrder(apiKey, JsonPath.read(created, "$.id"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        // Then
        assertThat(fetched).isEqualTo(created);
    }

    @Test
    void getOrderOfAnotherMerchantLooksLikeMissingOrder() throws Exception {
        // Given
        String ownerKey = signUpMerchant();
        String otherKey = signUpMerchant();
        String created = createOrder(ownerKey, "{\"amountPaise\": 100}").andReturn().getResponse().getContentAsString();

        // When / Then
        getOrder(otherKey, JsonPath.read(created, "$.id"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(OrderService.ORDER_NOT_FOUND));
        getOrder(otherKey, UUID.randomUUID().toString())
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(OrderService.ORDER_NOT_FOUND));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "{\"amountPaise\": 0}",
        "{\"amountPaise\": -100}",
        "{}",
        "{\"amountPaise\": 100, \"receipt\": \"\"}",
        "{\"amountPaise\": 100, \"receipt\": \"rrrrrrrrrrrrrrrrrrrrrrrrrrrrrrrrrrrrrrrrrrrrrrrrrrrrrrrrrrrrrrrrr\"}"
    })
    void createOrderFailsValidation(String body) throws Exception {
        createOrder(signUpMerchant(), body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"amountPaise\": 10.5}", "{\"amountPaise\": \"100\"}"})
    void createOrderRejectsAmountThatIsNotWholeNumber(String body) throws Exception {
        createOrder(signUpMerchant(), body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST_BODY"));
    }

    @Test
    void createOrderRejectsFieldItWouldIgnore() throws Exception {
        // Silently creating an INR order here would charge a different currency than the merchant asked for
        createOrder(signUpMerchant(), "{\"amountPaise\": 100, \"currency\": \"USD\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST_BODY"));
    }

    @Test
    void receiptCanBeUsedOncePerMerchant() throws Exception {
        // Given
        String firstKey = signUpMerchant();
        String secondKey = signUpMerchant();
        String body = "{\"amountPaise\": 100, \"receipt\": \"shared-receipt\"}";
        createOrder(firstKey, body).andExpect(status().isCreated());

        // When / Then
        createOrder(firstKey, body)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(OrderService.RECEIPT_ALREADY_USED));
        createOrder(secondKey, body).andExpect(status().isCreated());
    }

    @Test
    void ordersWithoutReceiptNeverClash() throws Exception {
        String apiKey = signUpMerchant();
        createOrder(apiKey, "{\"amountPaise\": 100}").andExpect(status().isCreated());
        createOrder(apiKey, "{\"amountPaise\": 100}").andExpect(status().isCreated());
    }

    @Test
    void getOrderWithMalformedIdFailsValidation() throws Exception {
        getOrder(signUpMerchant(), "not-a-uuid")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details[0].field").value("orderId"));
    }

    private String signUpMerchant() {
        String email = "orders-" + UUID.randomUUID() + "@shop.in";
        return merchantService.signUp(new SignUpRequest("Test Shop", email)).apiKey();
    }

    private ResultActions createOrder(String apiKey, String body) throws Exception {
        return mockMvc.perform(post(ORDERS_PATH)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private ResultActions getOrder(String apiKey, String orderId) throws Exception {
        return mockMvc.perform(get(ORDERS_PATH + "/" + orderId).header(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey));
    }
}
