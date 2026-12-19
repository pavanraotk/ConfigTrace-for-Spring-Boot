package io.github.pavanraotk.configtrace.core.parse;

import io.github.pavanraotk.configtrace.core.model.ConfigurationProperty;
import io.github.pavanraotk.configtrace.core.model.Diagnostic;
import java.util.List;

/**
 * The outcome of parsing one file.
 *
 * @param properties  declarations in file order, possibly with duplicate canonical keys
 * @param diagnostics problems found
 * @param reliable    false if the file could not be analysed reliably. An unreliable file is never
 *                    treated as an empty, valid configuration (FR-011).
 */
public record ParseResult(List<ConfigurationProperty> properties, List<Diagnostic> diagnostics, boolean reliable) {

    public ParseResult {
        properties = List.copyOf(properties);
        diagnostics = List.copyOf(diagnostics);
    }

    public static ParseResult failed(Diagnostic diagnostic) {
        return new ParseResult(List.of(), List.of(diagnostic), false);
    }
}
