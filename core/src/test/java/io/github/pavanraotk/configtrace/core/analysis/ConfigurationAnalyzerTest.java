package io.github.pavanraotk.configtrace.core.analysis;

import static io.github.pavanraotk.configtrace.core.TestFiles.file;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.pavanraotk.configtrace.core.model.ComparisonRequest;
import io.github.pavanraotk.configtrace.core.model.ComparisonResult;
import io.github.pavanraotk.configtrace.core.model.ComparisonRow;
import io.github.pavanraotk.configtrace.core.model.ComparisonStatus;
import io.github.pavanraotk.configtrace.core.model.ConfigurationFile;
import io.github.pavanraotk.configtrace.core.model.Diagnostic;
import io.github.pavanraotk.configtrace.core.model.Origin;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CancellationException;
import org.junit.jupiter.api.Test;

class ConfigurationAnalyzerTest {

    private final ConfigurationAnalyzer analyzer = new ConfigurationAnalyzer();

    private static final ConfigurationFile BASE = file("application.yml", """
            server:
              port: 8080
            payment:
              timeout: 5000
            """);

    private ComparisonResult analyze(ConfigurationFile... files) {
        return analyzer.analyze(ComparisonRequest.allProfiles("src/main/resources", List.of(files)));
    }

    private static ComparisonRow row(ComparisonResult result, String key) {
        return result.rows().stream().filter(r -> r.key().equals(key)).findFirst().orElseThrow();
    }

    @Test
    void baseOnlyPropertyIsInheritedEverywhere() { // AT-001
        ComparisonResult result = analyze(BASE, file("application-dev.yml", "other: x\n"), file("application-prod.yml", "other: y\n"));

        ComparisonRow port = row(result, "server.port");
        assertEquals(Origin.BASE, port.base().origin());
        assertEquals(Origin.INHERITED, port.cell("dev").origin());
        assertEquals(Origin.INHERITED, port.cell("prod").origin());
        assertEquals(Set.of(ComparisonStatus.SAME), port.statuses());
    }

    @Test
    void profileOverrideIsDifferent() { // AT-002, AT-005
        ComparisonResult result = analyze(BASE, file("application-dev.yml", "a: 1\n"), file("application-prod.yml", "payment:\n  timeout: 30000\n"));

        ComparisonRow timeout = row(result, "payment.timeout");
        assertEquals(Origin.INHERITED, timeout.cell("dev").origin());
        assertEquals(Origin.OVERRIDE, timeout.cell("prod").origin());
        assertEquals("30000", timeout.cell("prod").value());
        assertTrue(timeout.has(ComparisonStatus.DIFFERENT));
    }

    @Test
    void profileOnlyPropertyIsAbsentElsewhere() { // AT-003
        ComparisonResult result = analyze(BASE, file("application-dev.yml", "payment:\n  api-url: dev-api\n"), file("application-uat.yml", "x: 1\n"));

        ComparisonRow url = row(result, "payment.api-url");
        assertEquals(Origin.ABSENT, url.base().origin());
        assertEquals(Origin.PROFILE_ONLY, url.cell("dev").origin());
        assertEquals(Origin.ABSENT, url.cell("uat").origin());
        assertTrue(url.has(ComparisonStatus.ABSENT));
    }

    @Test
    void overrideWithEqualValueIsSame() { // AT-004, AT-021
        ComparisonResult result = analyze(BASE, file("application-dev.yml", "server:\n  port: 8080\n"));

        ComparisonRow port = row(result, "server.port");
        assertEquals(Origin.OVERRIDE, port.cell("dev").origin());
        assertEquals(Set.of(ComparisonStatus.SAME), port.statuses());
    }

    @Test
    void propertiesTakePrecedenceOverYamlInSameLayer() { // AT-007
        ComparisonResult result = analyze(BASE, file("application.properties", "server.port=9090\n"));

        ComparisonRow port = row(result, "server.port");
        assertEquals("9090", port.base().value());
        assertTrue(port.base().source().filePath().endsWith("application.properties"));
    }

    @Test
    void invalidYamlIsNeverTreatedAsEmpty() { // AT-011
        ComparisonResult result = analyze(BASE, file("application-dev.yml", "a: b\n  c: d: e\n"));

        assertFalse(result.complete());
        assertEquals(Origin.UNSUPPORTED, row(result, "server.port").cell("dev").origin());
        assertTrue(row(result, "server.port").has(ComparisonStatus.UNKNOWN));
    }

    @Test
    void missingBaseIsInformational() { // AT-012
        ComparisonResult result = analyze(file("application-dev.yml", "a: 1\n"));

        assertEquals(Diagnostic.Code.MISSING_BASE, result.diagnostics().get(0).code());
        assertEquals(Diagnostic.Severity.INFO, result.diagnostics().get(0).severity());
        assertEquals(Origin.ABSENT, row(result, "a").base().origin());
        assertEquals(Origin.PROFILE_ONLY, row(result, "a").cell("dev").origin());
        assertTrue(result.complete());
    }

    @Test
    void configImportIsDisclosed() { // AT-014
        ComparisonResult result = analyze(file("application.yml", "spring:\n  config:\n    import: optional:file:.env\n"));

        assertFalse(result.complete());
        assertTrue(result.diagnostics().stream().anyMatch(d -> d.code() == Diagnostic.Code.UNSUPPORTED_FEATURE));
    }

    @Test
    void relaxedBindingMatchesAcrossLayers() { // AT-025
        ComparisonResult result = analyze(
                file("application.properties", "payment.apiUrl=base\n"), file("application-prod.yml", "payment:\n  api-url: prod\n"));

        assertEquals(1, result.rows().size());
        ComparisonRow url = result.rows().get(0);
        assertEquals("payment.api-url", url.key());
        assertEquals(Origin.OVERRIDE, url.cell("prod").origin());
        assertEquals(Set.of("payment.apiUrl", "payment.api-url"), url.originalKeys());
    }

    @Test
    void differentSpellingsInOneLayerAreDuplicates() { // AT-024, AT-026
        ComparisonResult result = analyze(file("application.yml", "payment:\n  apiUrl: a\n  api-url: b\n"));

        assertTrue(result.diagnostics().stream().anyMatch(d -> d.code() == Diagnostic.Code.DUPLICATE_DECLARATION));
        assertEquals(Origin.UNSUPPORTED, row(result, "payment.api-url").base().origin());
    }

    @Test
    void ymlAndYamlForSameLayerAreAmbiguous() {
        ComparisonResult result = analyze(BASE, file("application.yaml", "server:\n  port: 1\n"));

        assertTrue(result.diagnostics().stream().anyMatch(d -> d.code() == Diagnostic.Code.AMBIGUOUS_PRECEDENCE));
        assertFalse(result.complete());
    }

    @Test
    void analysesOnlySelectedProfilesInOrder() {
        ComparisonResult result = analyzer.analyze(new ComparisonRequest(
                "root",
                List.of(BASE, file("application-dev.yml", "a: 1\n"), file("application-prod.yml", "a: 2\n"), file("application-uat.yml", "a: 3\n")),
                List.of("prod", "dev")));

        assertEquals(List.of("dev", "prod", "uat"), result.discoveredProfiles());
        assertEquals(List.of("prod", "dev"), result.selectedProfiles());
        assertEquals(List.of("prod", "dev"), List.copyOf(row(result, "a").profiles().keySet()));
    }

    private ComparisonResult analyzeExcluding(Set<String> excluded, ConfigurationFile... files) {
        return analyzer.analyze(ComparisonRequest.excluding("root", List.of(files), excluded));
    }

    @Test
    void excludedProfileIsLeftOutWithItsKeys() { // US-010
        ComparisonResult result = analyzeExcluding(Set.of("dev"),
                BASE, file("application-dev.yml", "only-dev: x\n"), file("application-prod.yml", "only-prod: y\n"));

        assertEquals(List.of("dev", "prod"), result.discoveredProfiles());
        assertEquals(List.of("prod"), result.selectedProfiles());
        assertTrue(result.rows().stream().noneMatch(r -> r.key().equals("only-dev")));
        assertEquals(Set.of("prod"), row(result, "only-prod").profiles().keySet());
    }

    @Test
    void excludingAProfileChangesTheStatus() {
        ConfigurationFile dev = file("application-dev.yml", "server:\n  port: 9090\n");
        ConfigurationFile prod = file("application-prod.yml", "server:\n  port: 8080\n");

        assertEquals(Set.of(ComparisonStatus.DIFFERENT), row(analyze(BASE, dev, prod), "server.port").statuses());
        assertEquals(Set.of(ComparisonStatus.SAME), row(analyzeExcluding(Set.of("dev"), BASE, dev, prod), "server.port").statuses());
    }

    @Test
    void excludingEveryProfileLeavesBaseOnly() {
        ComparisonResult result = analyzeExcluding(Set.of("dev"), BASE, file("application-dev.yml", "a: 1\n"));

        assertEquals(List.of(), result.selectedProfiles());
        assertEquals(List.of("payment.timeout", "server.port"), result.rows().stream().map(ComparisonRow::key).toList());
        assertTrue(result.diagnostics().isEmpty());
    }

    @Test
    void staleExclusionIsIgnored() {
        ComparisonResult result = analyzeExcluding(Set.of("qa"), BASE, file("application-dev.yml", "a: 1\n"));

        assertEquals(List.of("dev"), result.selectedProfiles());
        assertTrue(result.diagnostics().isEmpty());
    }

    @Test
    void brokenExcludedProfileDoesNotMakeTheAnalysisIncomplete() {
        ComparisonResult result = analyzeExcluding(Set.of("dev"), BASE, file("application-dev.yml", "a: [unclosed\n"));

        assertTrue(result.complete());
        assertTrue(result.diagnostics().isEmpty());
    }

    @Test
    void identifiesMultiPartProfileNames() {
        ComparisonResult result = analyze(file("application-local-dev.yml", "a: 1\n"));

        assertEquals(List.of("local-dev"), result.discoveredProfiles());
    }

    @Test
    void marksSensitiveRows() {
        ComparisonResult result = analyze(file("application.yml", "spring:\n  datasource:\n    password: hunter2\n"));

        assertTrue(result.rows().get(0).sensitive());
        assertTrue(result.diagnostics().stream().noneMatch(d -> d.message().contains("hunter2")));
    }

    @Test
    void cancels() { // AT-023
        assertThrows(CancellationException.class,
                () -> analyzer.analyze(ComparisonRequest.allProfiles("root", List.of(BASE)), () -> true));
    }

    @Test
    void isDeterministic() {
        ConfigurationFile dev = file("application-dev.yml", "b: 1\na: 2\n");
        assertEquals(analyze(BASE, dev), analyze(dev, BASE));
    }
    @Test
    void unknownSelectedProfileIsReported() {
        ComparisonResult result = analyzer.analyze(new ComparisonRequest("root", List.of(BASE), List.of("qa")));

        assertEquals(List.of(), result.selectedProfiles());
        assertTrue(result.diagnostics().stream().anyMatch(d -> d.code() == Diagnostic.Code.UNKNOWN_PROFILE));
    }

    @Test
    void oversizedFileIsNotAnalysed() {
        String huge = "a=1\n".repeat(io.github.pavanraotk.configtrace.core.parse.ConfigParser.MAX_CONTENT_LENGTH / 4 + 1);
        ComparisonResult result = analyze(BASE, file("application-dev.properties", huge));

        assertTrue(result.diagnostics().stream().anyMatch(d -> d.code() == Diagnostic.Code.FILE_TOO_LARGE));
        assertEquals(Origin.UNSUPPORTED, row(result, "server.port").cell("dev").origin());
    }

    @Test
    void propertiesOverrideResolvesYamlDuplicate() {
        ComparisonResult result = analyze(
                file("application.yml", "payment:\n  apiUrl: a\n  api-url: b\n"),
                file("application.properties", "payment.api-url=c\n"));

        ComparisonRow url = row(result, "payment.api-url");
        assertEquals(Origin.BASE, url.base().origin());
        assertEquals("c", url.base().value());
    }

    @Test
    void inheritedListIsUnsupportedInEveryProfile() {
        ComparisonResult result = analyze(file("application.yml", "hosts:\n  - a\n"), file("application-dev.yml", "x: 1\n"));

        assertEquals(Origin.UNSUPPORTED, row(result, "hosts").cell("dev").origin());
        assertTrue(row(result, "hosts").has(ComparisonStatus.UNKNOWN));
    }

    @Test
    void noFilesGivesEmptyResult() {
        ComparisonResult result = analyze();

        assertTrue(result.rows().isEmpty());
        assertEquals(Diagnostic.Code.MISSING_BASE, result.diagnostics().get(0).code());
    }
    @Test
    void singleProfileOverridingBaseIsDifferent() {
        ComparisonResult result = analyze(BASE, file("application-prod.yml", "payment:\n  timeout: 30000\n"));

        assertEquals(Set.of(ComparisonStatus.DIFFERENT), row(result, "payment.timeout").statuses());
        assertEquals(Set.of(ComparisonStatus.SAME), row(result, "server.port").statuses());
    }

    @Test
    void keyMissingFromBaseIsNotAbsent() {
        ComparisonResult result = analyze(BASE, file("application-dev.yml", "a: 1\n"), file("application-prod.yml", "a: 1\n"));

        assertEquals(Set.of(ComparisonStatus.SAME), row(result, "a").statuses());
    }

    @Test
    void unsupportedBaseValueIsUnknown() {
        ComparisonResult result = analyze(file("application.yml", "hosts:\n  - a\n"), file("application-dev.yml", "hosts: b\n"));

        ComparisonRow hosts = row(result, "hosts");
        assertEquals(Origin.OVERRIDE, hosts.cell("dev").origin());
        assertEquals(Set.of(ComparisonStatus.UNKNOWN), hosts.statuses());
    }
}
