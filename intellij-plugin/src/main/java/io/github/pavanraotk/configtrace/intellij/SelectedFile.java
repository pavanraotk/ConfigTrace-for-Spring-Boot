package io.github.pavanraotk.configtrace.intellij;

/**
 * A file picked for manual comparison.
 *
 * @param url   IntelliJ virtual file URL; the file may no longer exist
 * @param label column name
 */
record SelectedFile(String url, String label) {}
