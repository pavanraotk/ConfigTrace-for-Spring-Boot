package io.github.pavanraotk.configtrace.core.model;

/** Row-level comparison flags (FR-006). A row may carry more than one. */
public enum ComparisonStatus {
    /** Present and equivalent across all selected profiles. */
    SAME("Same"),
    /** At least two comparable profile values differ. */
    DIFFERENT("Different"),
    /** At least one selected profile has no supported local definition. */
    ABSENT("Absent"),
    /** Analysis is incomplete or unreliable. */
    UNKNOWN("Unknown");

    private final String label;

    ComparisonStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
