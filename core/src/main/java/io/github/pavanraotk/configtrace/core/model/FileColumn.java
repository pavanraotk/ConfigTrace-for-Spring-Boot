package io.github.pavanraotk.configtrace.core.model;

import java.util.Objects;

/**
 * One column of an independent file comparison (CT-103).
 *
 * @param label       user-chosen column name. Display text only: never treated as a Spring profile
 * @param path        path used for diagnostics and navigation
 * @param displayPath path to show to users and in copied text, without personal folders
 */
public record FileColumn(String label, String path, String displayPath) {

    public FileColumn {
        Objects.requireNonNull(label, "label");
        Objects.requireNonNull(path, "path");
        Objects.requireNonNull(displayPath, "displayPath");
    }
}
