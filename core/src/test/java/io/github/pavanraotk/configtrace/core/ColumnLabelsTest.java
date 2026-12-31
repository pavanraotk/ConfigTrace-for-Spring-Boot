package io.github.pavanraotk.configtrace.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** CT-103: default column names and validation. */
class ColumnLabelsTest {

    @ParameterizedTest
    @CsvSource({
        "src/main/resources/application.yml, Main",
        "src/test/resources/application.yml, Test",
        "src/integrationTest/resources/application.yaml, Integration Test",
        "componenttest/src/test/resources/application.yml, componenttest Test",
        "config/application.properties, config",
        "config/payment-limits.yml, payment-limits",
        "src/main/resources/application-dev.yml, application-dev",
        "application.yml, application",
        "/src/application.yml, src",
        ".yml, .yml",
    })
    void suggestsLabelFromLocation(String path, String expected) {
        assertEquals(expected, ColumnLabels.suggest(path, List.of()));
    }

    @Test
    void suggestionsAreAlwaysUnique() {
        List<String> labels = new ArrayList<>();
        for (String path : List.of(
                "src/main/resources/limits.yml", "src/test/resources/limits.yml", "src/test/resources/limits.yaml",
                "a/x/src/main/resources/application.yml", "b/x/src/main/resources/application.yml",
                "status.yml", "property.yml")) {
            labels.add(ColumnLabels.suggest(path, labels));
        }

        assertEquals(List.of("limits", "limits (Test)", "limits (Test) 2", "x Main", "x Main 2", "status 2", "property 2"), labels);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "\t\n", "main", " MAIN ", "Unit  test", "Property", "status"})
    void rejectsBlankAndAmbiguousLabels(String label) {
        assertNotNull(ColumnLabels.problem(label, List.of("Main", "Unit Test")));
    }

    @Test
    void acceptsDistinctLabels() {
        assertNull(ColumnLabels.problem("Component Test", List.of("Main", "Unit Test")));
        assertNull(ColumnLabels.problem("prod", List.of()));
    }
}
