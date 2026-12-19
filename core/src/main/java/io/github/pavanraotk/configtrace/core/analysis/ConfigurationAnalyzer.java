package io.github.pavanraotk.configtrace.core.analysis;

import io.github.pavanraotk.configtrace.core.SensitiveKeyDetector;
import io.github.pavanraotk.configtrace.core.model.ComparisonCell;
import io.github.pavanraotk.configtrace.core.model.ComparisonRequest;
import io.github.pavanraotk.configtrace.core.model.ComparisonResult;
import io.github.pavanraotk.configtrace.core.model.ComparisonRow;
import io.github.pavanraotk.configtrace.core.model.ComparisonStatus;
import io.github.pavanraotk.configtrace.core.model.ConfigFormat;
import io.github.pavanraotk.configtrace.core.model.ConfigurationFile;
import io.github.pavanraotk.configtrace.core.model.ConfigurationProperty;
import io.github.pavanraotk.configtrace.core.model.Diagnostic;
import io.github.pavanraotk.configtrace.core.model.Origin;
import io.github.pavanraotk.configtrace.core.parse.ConfigParser;
import io.github.pavanraotk.configtrace.core.parse.ParseResult;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.CancellationException;
import java.util.function.BooleanSupplier;

/**
 * Builds a profile snapshot for each selected profile on top of the base configuration (FR-004)
 * and compares them (FR-005, FR-006).
 *
 * <p>Deterministic: identical inputs always give identical results (NFR-003). Stateless and safe
 * to share between threads.
 */
public final class ConfigurationAnalyzer {

    /** Spring features that change resolution in ways ConfigTrace does not model yet (FR-012). */
    private static final List<String> UNSUPPORTED_SPRING_KEYS = List.of(
            "spring.config.import",
            "spring.config.activate.on-profile",
            "spring.config.location",
            "spring.config.additional-location",
            "spring.profiles.group",
            "spring.profiles.include",
            "spring.profiles.active");

    private final SensitiveKeyDetector sensitiveKeyDetector;

    public ConfigurationAnalyzer() {
        this(new SensitiveKeyDetector());
    }

    public ConfigurationAnalyzer(SensitiveKeyDetector sensitiveKeyDetector) {
        this.sensitiveKeyDetector = sensitiveKeyDetector;
    }

    public ComparisonResult analyze(ComparisonRequest request) {
        return analyze(request, () -> false);
    }

    /**
     * Runs the analysis.
     *
     * @param cancelled polled between files; when it returns true the analysis stops with
     *                  {@link CancellationException} (NFR-001)
     */
    public ComparisonResult analyze(ComparisonRequest request, BooleanSupplier cancelled) {
        List<Diagnostic> diagnostics = new ArrayList<>();

        Map<String, List<ConfigurationFile>> filesByLayer = new TreeMap<>(Comparator.nullsFirst(Comparator.naturalOrder()));
        for (ConfigurationFile file : request.files()) {
            filesByLayer.computeIfAbsent(file.profile(), k -> new ArrayList<>()).add(file);
        }

        List<String> discovered = filesByLayer.keySet().stream().filter(Objects::nonNull).toList();
        List<String> selected = selectProfiles(request.selectedProfiles(), discovered, diagnostics).stream()
                .filter(profile -> !request.excludedProfiles().contains(profile))
                .toList();

        Layer base;
        if (filesByLayer.containsKey(null)) {
            base = Layer.load(filesByLayer.get(null), diagnostics, cancelled);
        } else {
            base = Layer.empty();
            diagnostics.add(Diagnostic.info(
                    Diagnostic.Code.MISSING_BASE,
                    "No base configuration (application.yml, application.yaml or application.properties) found; profile values are shown as profile-only",
                    null));
        }

        Map<String, Layer> profileLayers = new LinkedHashMap<>();
        for (String profile : selected) {
            profileLayers.put(profile, Layer.load(filesByLayer.get(profile), diagnostics, cancelled));
        }

        reportUnsupportedSpringFeatures(base, diagnostics);
        profileLayers.values().forEach(layer -> reportUnsupportedSpringFeatures(layer, diagnostics));

        Set<String> keys = new TreeSet<>(base.properties.keySet());
        profileLayers.values().forEach(layer -> keys.addAll(layer.properties.keySet()));

        List<ComparisonRow> rows = new ArrayList<>(keys.size());
        for (String key : keys) {
            rows.add(buildRow(key, base, profileLayers));
        }

        boolean complete = diagnostics.stream().noneMatch(d -> d.severity() != Diagnostic.Severity.INFO)
                && rows.stream().noneMatch(row -> row.has(ComparisonStatus.UNKNOWN));
        return new ComparisonResult(request.configurationRoot(), discovered, selected, rows, diagnostics, complete);
    }

    private static List<String> selectProfiles(List<String> requested, List<String> discovered, List<Diagnostic> diagnostics) {
        if (requested.isEmpty()) {
            return discovered;
        }
        List<String> selected = new ArrayList<>();
        for (String profile : requested) {
            if (discovered.contains(profile)) {
                if (!selected.contains(profile)) {
                    selected.add(profile);
                }
            } else {
                diagnostics.add(Diagnostic.warning(
                        Diagnostic.Code.UNKNOWN_PROFILE, "Selected profile '" + profile + "' has no configuration files", null, 0));
            }
        }
        return selected;
    }

    private ComparisonRow buildRow(String key, Layer base, Map<String, Layer> profileLayers) {
        Set<String> spellings = new TreeSet<>(base.spellings.getOrDefault(key, Set.of()));
        profileLayers.values().forEach(layer -> spellings.addAll(layer.spellings.getOrDefault(key, Set.of())));

        ComparisonCell baseCell = baseCell(key, base);
        Map<String, ComparisonCell> cells = new LinkedHashMap<>();
        profileLayers.forEach((profile, layer) -> cells.put(profile, profileCell(key, base, layer)));

        Set<ComparisonStatus> statuses = statuses(baseCell, cells.values());
        return new ComparisonRow(key, spellings, sensitiveKeyDetector.isSensitive(key), baseCell, cells, statuses);
    }

    private static ComparisonCell baseCell(String key, Layer base) {
        ConfigurationProperty property = base.properties.get(key);
        if (!base.reliable || base.ambiguousKeys.contains(key)) {
            return ComparisonCell.unsupported(property);
        }
        if (property == null) {
            return ComparisonCell.absent();
        }
        return property.isSupported() ? ComparisonCell.of(Origin.BASE, property) : ComparisonCell.unsupported(property);
    }

    private static ComparisonCell profileCell(String key, Layer base, Layer profile) {
        ConfigurationProperty own = profile.properties.get(key);
        ConfigurationProperty inherited = base.properties.get(key);

        if (!profile.reliable || !base.reliable) {
            return ComparisonCell.unsupported(own != null ? own : inherited);
        }
        if (own != null) {
            if (profile.ambiguousKeys.contains(key) || !own.isSupported()) {
                return ComparisonCell.unsupported(own);
            }
            return ComparisonCell.of(inherited != null ? Origin.OVERRIDE : Origin.PROFILE_ONLY, own);
        }
        if (inherited != null) {
            if (base.ambiguousKeys.contains(key) || !inherited.isSupported()) {
                return ComparisonCell.unsupported(inherited);
            }
            return ComparisonCell.of(Origin.INHERITED, inherited);
        }
        return ComparisonCell.absent();
    }

    /**
     * Base takes part in the value comparison, so a single profile that overrides base with a new
     * value is Different. A key missing from Base is normal (profile-specific keys) and does not
     * set Absent: Absent means missing from at least one selected profile (FR-006).
     */
    private static Set<ComparisonStatus> statuses(ComparisonCell base, Iterable<ComparisonCell> profiles) {
        EnumSet<ComparisonStatus> statuses = EnumSet.noneOf(ComparisonStatus.class);
        Set<String> values = new HashSet<>();
        switch (base.origin()) {
            case ABSENT -> { }
            case UNSUPPORTED -> statuses.add(ComparisonStatus.UNKNOWN);
            default -> values.add(base.value());
        }
        for (ComparisonCell cell : profiles) {
            switch (cell.origin()) {
                case ABSENT -> statuses.add(ComparisonStatus.ABSENT);
                case UNSUPPORTED -> statuses.add(ComparisonStatus.UNKNOWN);
                default -> values.add(cell.value());
            }
        }
        if (values.size() > 1) {
            statuses.add(ComparisonStatus.DIFFERENT);
        }
        if (statuses.isEmpty()) {
            statuses.add(ComparisonStatus.SAME);
        }
        return statuses;
    }

    private static void reportUnsupportedSpringFeatures(Layer layer, List<Diagnostic> diagnostics) {
        for (ConfigurationProperty property : layer.properties.values()) {
            String key = property.canonicalKey();
            for (String feature : UNSUPPORTED_SPRING_KEYS) {
                if (key.equals(feature) || key.startsWith(feature + ".") || key.startsWith(feature + "[")) {
                    diagnostics.add(Diagnostic.warning(
                            Diagnostic.Code.UNSUPPORTED_FEATURE,
                            feature + " is not evaluated; results may differ from the runtime configuration",
                            property.source().filePath(),
                            property.source().line()));
                    break;
                }
            }
        }
    }

    /** One configuration layer (base or a single profile) after merging its files. */
    private static final class Layer {
        final Map<String, ConfigurationProperty> properties = new HashMap<>();
        final Map<String, Set<String>> spellings = new HashMap<>();
        final Set<String> ambiguousKeys = new HashSet<>();
        boolean reliable = true;

        static Layer empty() {
            return new Layer();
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
}
