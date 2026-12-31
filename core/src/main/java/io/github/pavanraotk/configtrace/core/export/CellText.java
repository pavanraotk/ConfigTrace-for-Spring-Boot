package io.github.pavanraotk.configtrace.core.export;

import io.github.pavanraotk.configtrace.core.SensitiveKeyDetector;
import io.github.pavanraotk.configtrace.core.model.ComparisonCell;
import io.github.pavanraotk.configtrace.core.model.ComparisonRow;
import io.github.pavanraotk.configtrace.core.model.ComparisonStatus;
import io.github.pavanraotk.configtrace.core.model.Origin;
import java.util.stream.Collectors;

/** Text labels shared by the matrix UI and clipboard export, so both read the same (FR-013). */
public final class CellText {

    public static final String ABSENT = "Absent";
    public static final String UNSUPPORTED = "Unsupported";
    public static final String EMPTY_VALUE = "\"\"";

    private CellText() {}

    /**
     * Returns the text for a cell.
     *
     * @param reveal show a sensitive value instead of the mask. Exports always pass false.
     */
    public static String value(ComparisonRow row, ComparisonCell cell, boolean reveal) {
        return switch (cell.origin()) {
            case ABSENT -> ABSENT;
            case UNSUPPORTED -> UNSUPPORTED;
            default -> {
                if (row.sensitive() && !reveal) {
                    yield SensitiveKeyDetector.MASK;
                }
                yield cell.value().isEmpty() ? EMPTY_VALUE : cell.value();
            }
        };
    }

    /** Returns the value followed by its origin for profile cells, for example {@code 8080 (inherited)}.
     * Independently compared files have no inheritance, so their values get no suffix. */
    public static String valueWithOrigin(ComparisonRow row, ComparisonCell cell, boolean reveal) {
        String value = value(row, cell, reveal);
        Origin origin = cell.origin();
        return origin.hasComparableValue() && origin != Origin.BASE && origin != Origin.DECLARED ? value + " (" + origin.label() + ")" : value;
    }

    public static String statuses(ComparisonRow row) {
        return row.statuses().stream().map(ComparisonStatus::label).collect(Collectors.joining(", "));
    }
}
