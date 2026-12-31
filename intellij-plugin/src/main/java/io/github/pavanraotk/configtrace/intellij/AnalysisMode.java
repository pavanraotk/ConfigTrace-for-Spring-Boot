package io.github.pavanraotk.configtrace.intellij;

/** How the tool window chooses what to compare (CT-102). */
enum AnalysisMode {
    /** Base and profile files discovered in one folder, with profile inheritance. The default. */
    AUTOMATIC("Profiles in a folder (automatic)"),
    /** Files picked by the user, compared independently. */
    MANUAL("Selected files (manual)");

    private final String label;

    AnalysisMode(String label) {
        this.label = label;
    }

    String label() {
        return label;
    }
}
