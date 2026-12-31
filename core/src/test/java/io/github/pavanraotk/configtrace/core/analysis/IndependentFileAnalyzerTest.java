package io.github.pavanraotk.configtrace.core.analysis;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.pavanraotk.configtrace.core.export.CellText;
import io.github.pavanraotk.configtrace.core.export.MatrixExporter;
import io.github.pavanraotk.configtrace.core.model.ComparisonResult;
import io.github.pavanraotk.configtrace.core.model.ComparisonRow;
import io.github.pavanraotk.configtrace.core.model.ComparisonStatus;
import io.github.pavanraotk.configtrace.core.model.ConfigurationFile;
import io.github.pavanraotk.configtrace.core.model.Diagnostic;
import io.github.pavanraotk.configtrace.core.model.FileColumn;
import io.github.pavanraotk.configtrace.core.model.IndependentSource;
import io.github.pavanraotk.configtrace.core.model.Origin;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CancellationException;
import org.junit.jupiter.api.Test;

/** CT-104: selected files are compared side by side, with no inheritance between them. */
class IndependentFileAnalyzerTest {

    private static FileColumn column(String label, String path) {
        return new FileColumn(label, "/project/" + path, path);
    }

    private static IndependentSource source(String label, String path, String content) {
        FileColumn column = column(label, path);
        return IndependentSource.of(column, ConfigurationFile.independent(column.path(), content).orElseThrow());
    }

    private static IndependentSource missing(String label, String path) {
        FileColumn column = column(label, path);
        return IndependentSource.unavailable(column, Diagnostic.error(
                Diagnostic.Code.MISSING_FILE, "Selected file not found", column.path(), 0));
    }

    private static ComparisonResult analyze(IndependentSource... sources) {
        return new IndependentFileAnalyzer().analyze(List.of(sources), () -> false);
    }

    private static ComparisonRow row(ComparisonResult result, String key) {
        return result.rows().stream().filter(r -> r.key().equals(key)).findFirst().orElseThrow();
    }

    @Test
    void neverInheritsOrOverrides() {
        // File names that would form base + profile layers in automatic mode.
        ComparisonResult result = analyze(
                source("Main", "src/main/resources/application.yml", "a: 1\nb: 2\n"),
                source("dev", "src/main/resources/application-dev.yml", "a: 3\n"));

        assertFalse(result.hasBase());
        assertEquals(List.of("Main", "dev"), result.columns());
        assertTrue(result.selectedProfiles().isEmpty());
        assertEquals(Origin.DECLARED, row(result, "a").cell("Main").origin());
        assertEquals(Origin.DECLARED, row(result, "a").cell("dev").origin());
        assertEquals(Origin.ABSENT, row(result, "b").cell("dev").origin());
        for (ComparisonRow row : result.rows()) {
            assertFalse(row.hasOrigin(Origin.INHERITED) || row.hasOrigin(Origin.OVERRIDE) || row.hasOrigin(Origin.PROFILE_ONLY));
        }
        assertTrue(result.complete());
    }

    @Test
    void classifiesIdenticalDifferingAndAbsent() {
        ComparisonResult result = analyze(
                source("A", "a/application.yml", "same: x\ndiff: 1\nboth: 1\nonly-a: 1\n"),
                source("B", "b/application.yml", "same: x\ndiff: 2\nboth: 2\n"),
                source("C", "c/application.yml", "same: x\ndiff: 1\n"));

        assertEquals(Set.of(ComparisonStatus.SAME), row(result, "same").statuses());
        assertEquals(Set.of(ComparisonStatus.DIFFERENT), row(result, "diff").statuses());
        assertEquals(Set.of(ComparisonStatus.DIFFERENT, ComparisonStatus.ABSENT), row(result, "both").statuses());
        assertEquals(Set.of(ComparisonStatus.ABSENT), row(result, "only-a").statuses());
    }

    @Test
    void emptyValueIsDeclaredNotAbsent() {
        ComparisonResult result = analyze(
                source("A", "a.yml", "k: \"\"\n"), source("B", "b.properties", "other=1\n"));

        ComparisonRow k = row(result, "k");
        assertEquals("\"\"", CellText.valueWithOrigin(k, k.cell("A"), false));
        assertEquals("Absent", CellText.valueWithOrigin(k, k.cell("B"), false));
    }

    @Test
    void matchesRelaxedBindingAcrossFormats() {
        ComparisonResult result = analyze(
                source("Yaml", "x/one.yaml", "payment:\n  apiUrl: u\n"),
                source("Properties", "y/two.properties", "payment.api_url=u\n"));

        assertEquals(1, result.rows().size());
        ComparisonRow row = result.rows().get(0);
        assertEquals("payment.api-url", row.key());
        assertEquals(Set.of("payment.apiUrl", "payment.api_url"), row.originalKeys());
        assertEquals(Set.of(ComparisonStatus.SAME), row.statuses());
        assertEquals("/project/y/two.properties", row.cell("Properties").source().filePath());
    }

    @Test
    void columnsFollowTheGivenOrder() {
        ComparisonResult result = analyze(
                source("Zeta", "z.yml", "a: 1\n"), source("Alpha", "a.yml", "a: 1\n"), source("Mid", "m.yml", "a: 1\n"));

        assertEquals(List.of("Zeta", "Alpha", "Mid"), result.columns());
        assertEquals(List.of("Zeta", "Alpha", "Mid"), List.copyOf(result.rows().get(0).profiles().keySet()));
    }

    @Test
    void ymlAndYamlWithTheSameNameAreNotAmbiguous() {
        ComparisonResult result = analyze(
                source("yml", "r/application.yml", "a: 1\n"), source("yaml", "r/application.yaml", "a: 1\n"));

        assertTrue(result.diagnostics().isEmpty());
        assertEquals(Set.of(ComparisonStatus.SAME), row(result, "a").statuses());
    }

    @Test
    void missingAndInvalidFilesAreUnknownNotEmpty() {
        ComparisonResult result = analyze(
                source("Good", "good.yml", "a: 1\n"), missing("Gone", "gone.yml"), source("Bad", "bad.yml", "a: [1\nb: 2\n"));

        ComparisonRow a = row(result, "a");
        assertEquals("1", a.cell("Good").value()); // a broken neighbour does not affect other files
        assertEquals(Origin.UNSUPPORTED, a.cell("Gone").origin());
        assertEquals(Origin.UNSUPPORTED, a.cell("Bad").origin());
        assertEquals(Set.of(ComparisonStatus.UNKNOWN), a.statuses());
        assertFalse(result.complete());
        assertEquals(List.of(Diagnostic.Code.MISSING_FILE, Diagnostic.Code.INVALID_SYNTAX),
                result.diagnostics().stream().map(Diagnostic::code).toList());
    }

    @Test
    void keepsParsingRestrictionsAndFeatureDiagnostics() {
        ComparisonResult result = analyze(
                source("List", "l.yml", "origins:\n  - a\nspring:\n  config:\n    import: x.yml\n"),
                source("Multi", "m.yml", "a: 1\n---\na: 2\n"),
                source("Dup", "d.properties", "a=1\na=2\n"));

        assertEquals(Set.of(Diagnostic.Code.UNSUPPORTED_STRUCTURE, Diagnostic.Code.UNSUPPORTED_FEATURE,
                        Diagnostic.Code.DUPLICATE_DECLARATION),
                Set.copyOf(result.diagnostics().stream().map(Diagnostic::code).toList()));
        assertEquals(Origin.UNSUPPORTED, row(result, "origins").cell("List").origin());
        assertEquals(Origin.UNSUPPORTED, row(result, "a").cell("Multi").origin());
        assertEquals(Origin.UNSUPPORTED, row(result, "a").cell("Dup").origin());
    }

    @Test
    void exportsLabelsAndPathsWithMaskedSecrets() {
        ComparisonResult result = analyze(
                source("Main", "src/main/resources/application.yml", "db:\n  password: hunter2\nport: 1\n"),
                source("Unit | Test", "src/test/resources/application.yml", "port: 2\n"));

        String markdown = MatrixExporter.export(MatrixExporter.Format.MARKDOWN, result, result.rows());
        String tsv = MatrixExporter.export(MatrixExporter.Format.TSV, result, result.rows());

        assertTrue(markdown.contains("Main = src/main/resources/application.yml; Unit | Test = src/test/resources/application.yml"));
        assertTrue(markdown.contains("| Property | Main | Unit \\| Test | Status |"), markdown);
        assertTrue(markdown.contains("| db.password | ****** | Absent | Absent |"), markdown);
        assertTrue(markdown.contains("| port | 1 | 2 | Different |"), markdown);
        assertEquals("Property\tMain\tUnit | Test\tStatus", tsv.split("\n")[1]);
        assertFalse(markdown.contains("hunter2") || tsv.contains("hunter2"));
        assertFalse(markdown.contains("/project/")); // absolute paths stay out of copied text
    }

    @Test
    void rejectsDuplicateLabels() {
        assertThrows(IllegalArgumentException.class,
                () -> analyze(source("A", "a.yml", "a: 1\n"), source("A", "b.yml", "a: 1\n")));
    }

    @Test
    void stopsWhenCancelled() {
        assertThrows(CancellationException.class,
                () -> new IndependentFileAnalyzer().analyze(List.of(source("A", "a.yml", "a: 1\n")), () -> true));
    }

    @Test
    void acceptsAnyFileNameWithASupportedExtension() {
        assertTrue(ConfigurationFile.independent("/x/Limits.YML", "").isPresent());
        assertTrue(ConfigurationFile.independent("/x/a.b.properties", "").isPresent());
        assertTrue(ConfigurationFile.independent("/x/notes.txt", "").isEmpty());
        assertTrue(ConfigurationFile.independent("/x/yml", "").isEmpty());
        assertNull(ConfigurationFile.independent("/x/application-dev.yml", "").orElseThrow().profile());
    }

    @Test
    void noFilesGivesAnEmptyResult() {
        assertTrue(analyze().rows().isEmpty());
    }
}
