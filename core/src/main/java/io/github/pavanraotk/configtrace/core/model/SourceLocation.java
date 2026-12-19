package io.github.pavanraotk.configtrace.core.model;

/**
 * Where a property is declared.
 *
 * @param filePath path of the declaring file, as supplied in {@link ConfigurationFile#path()}
 * @param line     1-based line number
 */
public record SourceLocation(String filePath, int line) {}
