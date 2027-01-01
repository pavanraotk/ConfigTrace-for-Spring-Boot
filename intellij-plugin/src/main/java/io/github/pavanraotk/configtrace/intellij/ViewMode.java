package io.github.pavanraotk.configtrace.intellij;

/** How the tool window lays out the comparison (CT-203). Both show the same analysis result. */
enum ViewMode {
    /** One row per property with its full key. The default. */
    FLAT("Flat"),
    /** Properties grouped by the parts of their keys. */
    TREE("Tree");

    private final String label;

    ViewMode(String label) {
        this.label = label;
    }

    String label() {
        return label;
    }
}
