package io.github.pavanraotk.configtrace.core.analysis;

import io.github.pavanraotk.configtrace.core.SensitiveKeyDetector;
import io.github.pavanraotk.configtrace.core.model.ComparisonCell;
import io.github.pavanraotk.configtrace.core.model.ComparisonResult;
import io.github.pavanraotk.configtrace.core.model.ComparisonRow;
import io.github.pavanraotk.configtrace.core.model.Diagnostic;
import io.github.pavanraotk.configtrace.core.model.FileColumn;
import io.github.pavanraotk.configtrace.core.model.IndependentSource;
import io.github.pavanraotk.configtrace.core.model.Origin;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.CancellationException;
import java.util.function.BooleanSupplier;

/**
 * Compares individually selected files side by side (CT-104).
 *
 * <p>Every file stands alone: nothing is inherited or overridden between them, whatever their names,
 * folders or column labels. Parsing, key normalisation, masking and comparison statuses are the same
 * as in {@link ConfigurationAnalyzer}. Stateless and safe to share between threads.
 */
public final class IndependentFileAnalyzer {

    private final SensitiveKeyDetector sensitiveKeyDetector = new SensitiveKeyDetector();

    /**
     * Runs the comparison.
     *
     * @param sources   files to compare, in column order, with unique labels
     * @param cancelled polled between files; when it returns true the analysis stops with
     *                  {@link CancellationException} (NFR-001)
     */
    public ComparisonResult analyze(List<IndependentSource> sources, BooleanSupplier cancelled) {
        List<Diagnostic> diagnostics = new ArrayList<>();
        Map<String, Layer> layers = new LinkedHashMap<>();
        for (IndependentSource source : sources) {
            Layer layer;
            if (source.file() == null) {
                diagnostics.add(source.problem());
                layer = Layer.unavailable();
            } else {
                layer = Layer.load(List.of(source.file()), diagnostics, cancelled);
            }
            if (layers.put(source.column().label(), layer) != null) {
                throw new IllegalArgumentException("Duplicate column label: " + source.column().label());
            }
        }
        layers.values().forEach(layer -> ConfigurationAnalyzer.reportUnsupportedSpringFeatures(layer, diagnostics));

        Set<String> keys = new TreeSet<>();
        layers.values().forEach(layer -> keys.addAll(layer.properties.keySet()));
        List<ComparisonRow> rows = keys.stream().map(key -> buildRow(key, layers)).toList();

        List<FileColumn> columns = sources.stream().map(IndependentSource::column).toList();
        return ComparisonResult.ofFiles(
                columns, rows, diagnostics, ConfigurationAnalyzer.isComplete(rows, diagnostics));
    }

    private ComparisonRow buildRow(String key, Map<String, Layer> layers) {
        Set<String> spellings = new TreeSet<>();
        Map<String, ComparisonCell> cells = new LinkedHashMap<>();
        layers.forEach((label, layer) -> {
            spellings.addAll(layer.spellings.getOrDefault(key, Set.of()));
            cells.put(label, ConfigurationAnalyzer.ownCell(key, layer, Origin.DECLARED));
        });
        ComparisonCell noBase = ComparisonCell.absent();
        return new ComparisonRow(key, spellings, sensitiveKeyDetector.isSensitive(key), noBase, cells,
                ConfigurationAnalyzer.statuses(noBase, cells.values()));
    }
}
