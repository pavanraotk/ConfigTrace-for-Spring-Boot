package io.github.pavanraotk.configtrace.core.analysis;

import io.github.pavanraotk.configtrace.core.model.ConfigFormat;
import io.github.pavanraotk.configtrace.core.model.ConfigurationFile;
import io.github.pavanraotk.configtrace.core.model.ConfigurationProperty;
import io.github.pavanraotk.configtrace.core.model.Diagnostic;
import io.github.pavanraotk.configtrace.core.parse.ConfigParser;
import io.github.pavanraotk.configtrace.core.parse.ParseResult;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.CancellationException;
import java.util.function.BooleanSupplier;

/** One configuration layer (base, a single profile, or one independently compared file) after merging its files. */
final class Layer {
    final Map<String, ConfigurationProperty> properties = new HashMap<>();
    final Map<String, Set<String>> spellings = new HashMap<>();
    final Set<String> ambiguousKeys = new HashSet<>();
    boolean reliable = true;

    static Layer empty() {
        return new Layer();
    }

    /** A layer whose file could not be read. Never the same as an empty one (FR-011). */
    static Layer unavailable() {
        Layer layer = new Layer();
        layer.reliable = false;
        return layer;
    }

    /**
     * Loads a layer. YAML is applied first and {@code .properties} second, so properties take
     * precedence (FR-004, AT-007).
     */
    static Layer load(List<ConfigurationFile> files, List<Diagnostic> diagnostics, BooleanSupplier cancelled) {
        Layer layer = new Layer();
        List<ConfigurationFile> yaml = files.stream()
                .filter(f -> f.format() == ConfigFormat.YAML)
                .sorted(Comparator.comparing(ConfigurationFile::path))
                .toList();
        List<ConfigurationFile> properties =
                files.stream().filter(f -> f.format() == ConfigFormat.PROPERTIES).toList();

        if (yaml.size() > 1) {
            for (ConfigurationFile file : yaml) {
                diagnostics.add(Diagnostic.error(
                        Diagnostic.Code.AMBIGUOUS_PRECEDENCE,
                        "Both .yml and .yaml files exist for the same layer; precedence between them is ambiguous",
                        file.path(),
                        0));
            }
            layer.reliable = false;
            yaml = List.of();
        }

        for (ConfigurationFile file : yaml) {
            layer.apply(file, diagnostics, cancelled);
        }
        for (ConfigurationFile file : properties) {
            layer.apply(file, diagnostics, cancelled);
        }
        return layer;
    }

    private void apply(ConfigurationFile file, List<Diagnostic> diagnostics, BooleanSupplier cancelled) {
        if (cancelled.getAsBoolean()) {
            throw new CancellationException();
        }
        ParseResult result = ConfigParser.forFormat(file.format()).parse(file);
        diagnostics.addAll(result.diagnostics());
        if (!result.reliable()) {
            reliable = false;
        }

        Map<String, ConfigurationProperty> fromFile = new LinkedHashMap<>();
        Set<String> duplicatesInFile = new HashSet<>();
        for (ConfigurationProperty property : result.properties()) {
            spellings.computeIfAbsent(property.canonicalKey(), k -> new TreeSet<>()).add(property.originalKey());
            ConfigurationProperty previous = fromFile.putIfAbsent(property.canonicalKey(), property);
            if (previous != null && duplicatesInFile.add(property.canonicalKey())) {
                diagnostics.add(Diagnostic.warning(
                        Diagnostic.Code.DUPLICATE_DECLARATION,
                        "Property " + property.canonicalKey() + " is declared more than once (lines "
                                + previous.source().line() + " and " + property.source().line() + ")",
                        file.path(),
                        property.source().line()));
            }
        }

        for (Map.Entry<String, ConfigurationProperty> entry : fromFile.entrySet()) {
            // A later, higher-precedence file replaces the value and any earlier ambiguity.
            properties.put(entry.getKey(), entry.getValue());
            if (duplicatesInFile.contains(entry.getKey())) {
                ambiguousKeys.add(entry.getKey());
            } else {
                ambiguousKeys.remove(entry.getKey());
            }
        }
    }
}
