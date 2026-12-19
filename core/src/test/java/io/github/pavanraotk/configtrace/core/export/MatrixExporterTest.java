package io.github.pavanraotk.configtrace.core.export;

import static io.github.pavanraotk.configtrace.core.TestFiles.file;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.pavanraotk.configtrace.core.analysis.ConfigurationAnalyzer;
import io.github.pavanraotk.configtrace.core.model.ComparisonRequest;
import io.github.pavanraotk.configtrace.core.model.ComparisonResult;
import java.util.List;
import org.junit.jupiter.api.Test;

class MatrixExporterTest {

    private final ComparisonResult result = new ConfigurationAnalyzer().analyze(ComparisonRequest.allProfiles("src/main/resources", List.of(
            file("application.yml", "server:\n  port: 8080\ndb:\n  password: hunter2\n"),
            file("application-prod.yml", "api:\n  url: a|b\n"))));

    @Test
    void exportsMarkdownWithMaskedSecrets() { // AT-028
        String markdown = MatrixExporter.export(MatrixExporter.Format.MARKDOWN, "src/main/resources", List.of("prod"), result.rows());

        assertFalse(markdown.contains("hunter2"));
        assertTrue(markdown.contains("| db.password | ****** | ****** (inherited) | Same |"));
        assertTrue(markdown.contains("| api.url | Absent | a\\|b (profile-only) | Same |"));
        assertTrue(markdown.startsWith("ConfigTrace: src/main/resources"));
    }

    @Test
    void exportsTsvForSelectedRows() { // AT-029
        String tsv = MatrixExporter.export(
                MatrixExporter.Format.TSV, "root", List.of("prod"), List.of(result.rows().get(2)));

        String[] lines = tsv.split("\n");
        assertEquals(3, lines.length);
        assertEquals("Property\tBase\tprod\tStatus", lines[1]);
        assertEquals("server.port\t8080\t8080 (inherited)\tSame", lines[2]);
    }
}
