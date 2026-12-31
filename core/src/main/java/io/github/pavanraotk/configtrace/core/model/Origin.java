package io.github.pavanraotk.configtrace.core.model;

/** Where a cell's value comes from (FR-006). Independent of {@link ComparisonStatus}. */
public enum Origin {
    /** Declared in the base configuration (Base column only). */
    BASE("base"),
    /** Declared in an independently compared file (manual comparison). Implies no inheritance. */
    DECLARED("declared"),
    /** Defined in base configuration and not overridden. */
    INHERITED("inherited"),
    /** Defined in both base and profile configuration. */
    OVERRIDE("override"),
    /** Defined only in the selected profile. */
    PROFILE_ONLY("profile-only"),
    /** Not defined in supported local files. Neutral, not an error. */
    ABSENT("absent"),
    /** Cannot be analysed reliably within the supported scope. */
    UNSUPPORTED("unsupported");

    private final String label;

    Origin(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    /** Returns true if the cell holds a value that can be compared. */
    public boolean hasComparableValue() {
        return this == BASE || this == DECLARED || this == INHERITED || this == OVERRIDE || this == PROFILE_ONLY;
    }
}
