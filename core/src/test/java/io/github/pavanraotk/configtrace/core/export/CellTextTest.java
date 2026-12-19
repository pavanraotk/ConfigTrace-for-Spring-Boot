package io.github.pavanraotk.configtrace.core.export;

import static io.github.pavanraotk.configtrace.core.TestFiles.file;
import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.pavanraotk.configtrace.core.SensitiveKeyDetector;
import io.github.pavanraotk.configtrace.core.analysis.ConfigurationAnalyzer;
import io.github.pavanraotk.configtrace.core.model.ComparisonRequest;
import io.github.pavanraotk.configtrace.core.model.ComparisonResult;
import io.github.pavanraotk.configtrace.core.model.ComparisonRow;
import java.util.List;
import org.junit.jupiter.api.Test;

class CellTextTest {

    private final ComparisonResult result = new ConfigurationAnalyzer().analyze(ComparisonRequest.allProfiles("root", List.of(
            file("application.yml", "a: 1\nsecret-token: abc\nempty: ''\nlist:\n  - x\n"),
            file("application-dev.yml", "b: 2\nc: 1\n"),
            file("application-prod.yml", "a: 9\n"),
            file("application-uat.yml", "c: 2\n"))));

    private ComparisonRow row(String key) {
        return result.rows().stream().filter(r -> r.key().equals(key)).findFirst().orElseThrow();
    }

    @Test
    void labelsEveryOrigin() {
        assertEquals("1", CellText.valueWithOrigin(row("a"), row("a").base(), false));
        assertEquals("1 (inherited)", CellText.valueWithOrigin(row("a"), row("a").cell("dev"), false));
        assertEquals("2 (profile-only)", CellText.valueWithOrigin(row("b"), row("b").cell("dev"), false));
        assertEquals(CellText.ABSENT, CellText.valueWithOrigin(row("b"), row("b").base(), false));
        assertEquals(CellText.UNSUPPORTED, CellText.valueWithOrigin(row("list"), row("list").base(), false));
    }

    @Test
    void showsEmptyValueDistinctly() {
        assertEquals(CellText.EMPTY_VALUE, CellText.value(row("empty"), row("empty").base(), false));
    }

    @Test
    void masksUnlessRevealed() {
        ComparisonRow secret = row("secret-token");
        assertEquals(SensitiveKeyDetector.MASK, CellText.value(secret, secret.base(), false));
        assertEquals("abc", CellText.value(secret, secret.base(), true));
    }

    @Test
    void joinsStatuses() {
        assertEquals("Same", CellText.statuses(row("empty")));
        assertEquals("Different", CellText.statuses(row("a")));
        assertEquals("Absent", CellText.statuses(row("b")));
        assertEquals("Different, Absent", CellText.statuses(row("c")));
    }
}
