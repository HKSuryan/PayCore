package com.paycore.payment.bank;

import java.net.http.HttpClient;
import java.util.Objects;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Talks to the mock bank over HTTP. Every call has a connect and a read timeout, so a hung bank costs a payment
 * request a few seconds instead of holding a server thread forever.
 */
public class HttpBankClient implements BankClient {

    static final String AUTHORIZATIONS_PATH = "/authorizations";
    /** Used when the bank declines without saying why, so a failed payment always records a reason. */
    static final String UNSPECIFIED_DECLINE_REASON = "DECLINED";

    private static final Logger log = LoggerFactory.getLogger(HttpBankClient.class);

    private final RestClient restClient;

    HttpBankClient(RestClient restClient) {
        this.restClient = restClient;
    }

    /**
     * Uses Java's own HttpClient, which never resends a POST by itself. The older HttpURLConnection can silently
     * resend one after a dropped connection, and a resent authorization could charge the customer twice.
     */
    public static HttpBankClient create(RestClient.Builder restClientBuilder, BankClientProperties properties) {
        HttpClient httpClient = HttpClient.newBuilder().connectTimeout(properties.connectTimeout()).build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(properties.readTimeout());
        RestClient restClient = restClientBuilder
                .baseUrl(properties.baseUrl().toString())
                .requestFactory(requestFactory)
                .build();
        return new HttpBankClient(restClient);
    }

    @Override
    public BankDecision authorize(BankAuthorizationRequest request) {
        try {
            MockBankAuthorizationResponse response = restClient.post()
                    .uri(AUTHORIZATIONS_PATH)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(MockBankAuthorizationRequest.from(request))
                    .retrieve()
                    .body(MockBankAuthorizationResponse.class);
            return toDecision(request.paymentId(), response);
        } catch (RestClientException exception) {
            // Covers timeouts, refused connections, error statuses and unreadable JSON alike
            log.warn("Bank call failed paymentId={} reason={}", request.paymentId(), exception.getMessage());
            throw new BankUnavailableException(exception);
        }
    }

    private static BankDecision toDecision(UUID paymentId, MockBankAuthorizationResponse response) {
        if (response == null || response.status() == null) {
            throw unreadableAnswer(paymentId, "no status");
        }
        return switch (response.status()) {
            case APPROVED -> approved(paymentId, response.bankReference());
            case DECLINED -> new BankDecision.Declined(
                    Objects.requireNonNullElse(response.declineReason(), UNSPECIFIED_DECLINE_REASON));
        };
    }

    private static BankDecision approved(UUID paymentId, String bankReference) {
        // Without the bank's reference, the payment could never be matched to the bank's records
        if (bankReference == null || bankReference.isBlank()) {
            throw unreadableAnswer(paymentId, "approval without a bank reference");
        }
        return new BankDecision.Approved(bankReference);
    }

    private static BankUnavailableException unreadableAnswer(UUID paymentId, String problem) {
        log.warn("Bank answer unusable paymentId={} problem={}", paymentId, problem);
        return new BankUnavailableException(new IllegalStateException("Bank answer unusable: " + problem));
    }
}
