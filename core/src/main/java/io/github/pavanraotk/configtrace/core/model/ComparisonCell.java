package io.github.pavanraotk.configtrace.core.model;

/**
 * One property's value in one column of the matrix.
 *
 * @param origin origin classification
 * @param value  raw value, or null if absent or unknown
 * @param type   value type, or null if absent
 * @param source declaration to navigate to, or null if there is none (FR-008)
 */
public record ComparisonCell(Origin origin, String value, ValueType type, SourceLocation source) {

    public static ComparisonCell absent() {
        return new ComparisonCell(Origin.ABSENT, null, null, null);
    }

    public static ComparisonCell unsupported(ConfigurationProperty known) {
        return known == null
                ? new ComparisonCell(Origin.UNSUPPORTED, null, null, null)
                : new ComparisonCell(Origin.UNSUPPORTED, known.value(), known.type(), known.source());
    }

    public static ComparisonCell of(Origin origin, ConfigurationProperty property) {
        return new ComparisonCell(origin, property.value(), property.type(), property.source());
    }
}
