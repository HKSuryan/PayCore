package com.paycore;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;

/**
 * Checks errors raised before Spring MVC runs. MockMvc skips the server's error handling, so these tests send
 * real HTTP requests to a running server.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(PostgresTestConfiguration.class)
class ApiErrorControllerIntegrationTest {

    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final int port;

    @Autowired
    ApiErrorControllerIntegrationTest(@LocalServerPort int port) {
        this.port = port;
    }

    @ParameterizedTest
    @ValueSource(strings = {"/v1//orders", "/v1/orders;jsessionid=1"})
    void urlRejectedBySecurityGetsErrorShape(String rejectedPath) throws Exception {
        // When
        HttpResponse<String> response = httpClient.send(
                HttpRequest.newBuilder(URI.create("http://localhost:" + port + rejectedPath)).build(),
                HttpResponse.BodyHandlers.ofString());

        // Then
        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(response.headers().firstValue("Content-Type")).hasValueSatisfying(
                contentType -> assertThat(contentType).startsWith("application/json"));
        String body = response.body();
        assertThat(JsonPath.<String>read(body, "$.code")).isEqualTo("BAD_REQUEST");
        assertThat(JsonPath.<String>read(body, "$.requestId"))
                .isEqualTo(response.headers().firstValue("X-Request-Id").orElseThrow());
        assertThat(JsonPath.<String>read(body, "$.timestamp")).isNotBlank();
    }
}
