package io.github.pavanraotk.configtrace.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class KeyNormalizerTest {

    @ParameterizedTest
    @CsvSource({
        "payment.apiUrl, payment.api-url",
        "payment.api-url, payment.api-url",
        "payment.api_url, payment.api-url",
        "Payment.ApiUrl, payment.api-url",
        "server.port, server.port",
        "oauth2.clientId, oauth2.client-id",
        "headers[X-Custom-Header], headers[X-Custom-Header]",
        "headers.[X-Custom-Header], headers.[X-Custom-Header]",
        "servers[0].hostName, servers[0].host-name",
    })
    void canonicalisesKeys(String key, String expected) {
        assertEquals(expected, KeyNormalizer.canonicalize(key));
    }
}
