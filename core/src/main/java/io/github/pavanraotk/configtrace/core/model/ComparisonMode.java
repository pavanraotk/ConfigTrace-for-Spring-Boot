package io.github.pavanraotk.configtrace.core.model;

/** How the columns of a comparison relate to each other. */
public enum ComparisonMode {
    /** Base plus profiles from one folder; profiles inherit from Base. */
    PROFILES,
    /** Individually selected files, with no inheritance between them (CT-104). */
    INDEPENDENT_FILES
}
