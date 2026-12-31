package io.github.pavanraotk.configtrace.core.model;

import java.util.Objects;

/**
 * One file to compare independently of all others (CT-104).
 *
 * @param column  the file's column
 * @param file    its content, or null if it could not be read
 * @param problem why the file could not be read, or null if it could. Exactly one of {@code file} and
 *                {@code problem} is set, so an unreadable file can never pass for an empty one
 */
public record IndependentSource(FileColumn column, ConfigurationFile file, Diagnostic problem) {

    public IndependentSource {
        Objects.requireNonNull(column, "column");
        if ((file == null) == (problem == null)) {
            throw new IllegalArgumentException("Exactly one of file and problem must be set");
        }
    }

    public static IndependentSource of(FileColumn column, ConfigurationFile file) {
        return new IndependentSource(column, file, null);
    }

    public static IndependentSource unavailable(FileColumn column, Diagnostic problem) {
        return new IndependentSource(column, null, problem);
    }
}
