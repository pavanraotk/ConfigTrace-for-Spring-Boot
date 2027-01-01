package io.github.pavanraotk.configtrace.core.fixtures;

import static io.github.pavanraotk.configtrace.core.fixtures.Fixtures.assertMatchesGolden;
import static io.github.pavanraotk.configtrace.core.fixtures.Fixtures.load;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.pavanraotk.configtrace.core.analysis.ConfigurationAnalyzer;
import io.github.pavanraotk.configtrace.core.analysis.IndependentFileAnalyzer;
import io.github.pavanraotk.configtrace.core.export.MatrixExporter;
import io.github.pavanraotk.configtrace.core.model.ComparisonRequest;
import io.github.pavanraotk.configtrace.core.model.ComparisonResult;
import io.github.pavanraotk.configtrace.core.model.ComparisonRow;
import io.github.pavanraotk.configtrace.core.model.ComparisonStatus;
import io.github.pavanraotk.configtrace.core.model.ConfigurationFile;
import io.github.pavanraotk.configtrace.core.model.Diagnostic;
import io.github.pavanraotk.configtrace.core.model.FileColumn;
import io.github.pavanraotk.configtrace.core.model.IndependentSource;
import io.github.pavanraotk.configtrace.core.model.Origin;
import io.github.pavanraotk.configtrace.core.tree.PropertyNode;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/**
 * End-to-end tests of the core pipeline (parse, resolve, compare, export) on realistic,
 * synthetic configuration folders read from disk.
 */
class FixtureProjectTest {

    private final ConfigurationAnalyzer analyzer = new ConfigurationAnalyzer();

    private ComparisonResult analyze(String fixture) {
        return analyzer.analyze(ComparisonRequest.allProfiles(fixture, load(fixture)));
    }

    private static ComparisonRow row(ComparisonResult result, String key) {
        return result.rows().stream().filter(r -> r.key().equals(key)).findFirst().orElseThrow();
    }

    @Test
    void paymentsServiceMatrixMatchesGolden() {
        ComparisonResult result = analyze("payments-service");

        assertMatchesGolden("payments-service/expected-matrix.md", MatrixExporter.export(
                MatrixExporter.Format.MARKDOWN, result.configurationRoot(), result.selectedProfiles(), result.rows()));
    }

    @Test
    void paymentsServiceClassifiesEveryScenario() {
        ComparisonResult result = analyze("payments-service");

        assertEquals(List.of("dev", "prod", "uat"), result.discoveredProfiles());
        assertTrue(result.complete(), () -> "Unexpected diagnostics: " + result.diagnostics());

        // .properties beats .yml in the base layer (AT-007)
        assertEquals("8081", row(result, "server.port").base().value());
        // relaxed binding across yml camelCase, yml kebab-case and properties snake_case (AT-025)
        ComparisonRow apiUrl = row(result, "payment.api-url");
        assertEquals(Set.of("payment.apiUrl", "payment.api-url", "payment.api_url"), apiUrl.originalKeys());
        assertEquals(Origin.OVERRIDE, apiUrl.cell("dev").origin());
        assertEquals("${PAYMENT_API_URL}", apiUrl.cell("prod").value()); // AT-013
        assertEquals(Origin.INHERITED, apiUrl.cell("uat").origin());
        // override with equal value is still Same in uat (AT-021); prod differs
        assertEquals(Origin.OVERRIDE, row(result, "payment.timeout").cell("uat").origin());
        assertTrue(row(result, "payment.timeout").has(ComparisonStatus.DIFFERENT));
        // empty value is not absent (AT-020)
        assertEquals("", row(result, "feature.new-checkout").cell("prod").value());
        // profile-only (AT-003)
        ComparisonRow logging = row(result, "logging.level.root");
        assertEquals(Origin.PROFILE_ONLY, logging.cell("dev").origin());
        assertEquals(Set.of(ComparisonStatus.ABSENT), logging.statuses());
    }

    @Test
    void paymentsServiceNeverExportsSecrets() { // AT-008, AT-028
        ComparisonResult result = analyze("payments-service");
        String exported = MatrixExporter.export(
                MatrixExporter.Format.TSV, result.configurationRoot(), result.selectedProfiles(), result.rows());

        assertTrue(row(result, "spring.datasource.password").sensitive());
        assertFalse(exported.contains("local-only-password"));
        assertFalse(exported.contains("DB_PASSWORD"));
    }

    @Test
    void servicesWithSameKeysAreAnalysedIndependently() { // AT-015
        ComparisonResult orders = analyze("orders-service");
        ComparisonResult payments = analyze("payments-service");

        assertEquals(List.of("dev"), orders.discoveredProfiles());
        assertEquals("9090", row(orders, "server.port").base().value());
        assertEquals("2", row(orders, "payment.timeout").cell("dev").value());
        assertEquals("8081", row(payments, "server.port").base().value());
        assertFalse(orders.rows().stream().anyMatch(r -> r.key().startsWith("logging")));
    }

    @Test
    void brokenServiceDisclosesEveryLimitation() { // AT-011, AT-014, AT-018, AT-022
        ComparisonResult result = analyze("broken-service");

        assertFalse(result.complete());
        Set<Diagnostic.Code> codes = result.diagnostics().stream().map(Diagnostic::code).collect(Collectors.toSet());
        assertEquals(Set.of(
                Diagnostic.Code.INVALID_SYNTAX,         // dev: bad YAML
                Diagnostic.Code.UNSUPPORTED_FEATURE,    // uat: multi-document; base: spring.config.import
                Diagnostic.Code.UNSUPPORTED_STRUCTURE), // base: list
                codes);

        ComparisonRow port = row(result, "server.port");
        assertEquals(Origin.BASE, port.base().origin());
        assertEquals(Origin.UNSUPPORTED, port.cell("dev").origin()); // parse failure is never "empty"
        assertEquals(Origin.UNSUPPORTED, port.cell("uat").origin());
        assertTrue(port.has(ComparisonStatus.UNKNOWN));
        assertEquals(Origin.UNSUPPORTED, row(result, "allowed.origins").base().origin());
    }

    @Test
    void multiModuleServiceMatchesGolden() { // CT-102, CT-103, CT-104: identical file names, custom labels and order
        ComparisonResult result = new IndependentFileAnalyzer().analyze(List.of(
                independent("Main", "src/main/resources/application.yml"),
                independent("Unit Test", "src/test/resources/application.yml"),
                independent("Component Test", "componenttest/src/test/resources/application.yml"),
                independent("Stub limits", "componenttest/src/test/resources/stub-limits.properties")), () -> false);

        assertTrue(result.complete(), () -> "Unexpected diagnostics: " + result.diagnostics());
        assertMatchesGolden("multi-module-service/expected-matrix.md",
                MatrixExporter.export(MatrixExporter.Format.MARKDOWN, result, result.rows()));
    }

    private static IndependentSource independent(String label, String path) {
        String fixturePath = "multi-module-service/" + path;
        return IndependentSource.of(new FileColumn(label, fixturePath, path),
                ConfigurationFile.independent(fixturePath, Fixtures.read(fixturePath)).orElseThrow());
    }

    @Test
    void largeServiceKeepsEveryRowInTheTree() { // CT-202: 1,000+ properties, four layers, YAML and properties
        ComparisonResult result = analyze("large-service/src/main/resources");

        assertTrue(result.complete(), () -> "Unexpected diagnostics: " + result.diagnostics());
        assertTrue(result.rows().size() >= 1000, () -> result.rows().size() + " rows");
        PropertyNode root = PropertyNode.treeOf(result.rows());
        List<ComparisonRow> shown = new ArrayList<>();
        root.forEachRow(shown::add);
        assertEquals(result.rows().size(), shown.size());
        assertEquals(Set.copyOf(result.rows()), Set.copyOf(shown));
        assertEquals(result.count(ComparisonStatus.DIFFERENT), root.differences());
        // declared as max-attempts in YAML and maxAttempts in properties
        assertEquals(Origin.OVERRIDE, row(result, "billing.client.retry.max-attempts").cell("prod").origin());
        // a value in prod and a parent everywhere
        assertEquals(Origin.PROFILE_ONLY, row(result, "billing.client.retry").cell("prod").origin());
    }

    @Test
    void diagnosticsPointAtFileAndLine() {
        ComparisonResult result = analyze("broken-service");

        Diagnostic syntax = result.diagnostics().stream()
                .filter(d -> d.code() == Diagnostic.Code.INVALID_SYNTAX).findFirst().orElseThrow();
        assertEquals("broken-service/application-dev.yml", syntax.filePath());
        assertEquals(3, syntax.line());
    }
}
