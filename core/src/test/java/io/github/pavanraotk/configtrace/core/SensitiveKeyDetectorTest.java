package io.github.pavanraotk.configtrace.core;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class SensitiveKeyDetectorTest {

    private final SensitiveKeyDetector detector = new SensitiveKeyDetector();

    @ParameterizedTest
    @ValueSource(strings = {
        "spring.datasource.password",
        "app.clientSecret",
        "app.api_key",
        "app.apiKey",
        "auth.token",
        "aws.access-key",
        "headers[X-Api-Key]",
    })
    void detectsSensitiveKeys(String key) {
        assertTrue(detector.isSensitive(key), key);
    }

    @Test
    void ignoresOrdinaryKeys() {
        assertFalse(detector.isSensitive("server.port"));
        assertFalse(detector.isSensitive("payment.api-url"));
    }
}
