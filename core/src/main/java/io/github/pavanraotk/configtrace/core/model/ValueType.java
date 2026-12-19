package io.github.pavanraotk.configtrace.core.model;

/** The type of a parsed value, where the source format allows it to be known. */
public enum ValueType {
    STRING,
    NUMBER,
    BOOLEAN,
    /** Declared with no value. Distinct from an absent property (AT-020). */
    EMPTY,
    /** A structure ConfigTrace cannot analyse reliably, such as a list (FR-003). */
    UNSUPPORTED
}
