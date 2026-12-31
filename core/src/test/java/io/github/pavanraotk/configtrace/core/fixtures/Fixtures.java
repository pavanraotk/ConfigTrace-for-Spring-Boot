package io.github.pavanraotk.configtrace.core.fixtures;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.pavanraotk.configtrace.core.model.ConfigurationFile;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/** Loads the synthetic configuration folders in {@code src/test/resources/fixtures}. */
final class Fixtures {

    private static final Path ROOT = Path.of(System.getProperty("configtrace.fixtures", "src/test/resources/fixtures"));

    private Fixtures() {}

    /**
     * Reads every supported file directly inside a fixture folder. Paths are relative
     * ({@code payments-service/application.yml}) so golden output is machine-independent.
     */
    static List<ConfigurationFile> load(String fixture) {
        try (Stream<Path> children = Files.list(ROOT.resolve(fixture))) {
            return children
                    .filter(Files::isRegularFile)
                    .sorted()
                    .map(path -> ConfigurationFile.fromPath(fixture + "/" + path.getFileName(), read(path)))
                    .flatMap(Optional::stream)
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Compares with a golden file, or rewrites it when run with {@code -PupdateGolden=true}. */
    static void assertMatchesGolden(String relativePath, String actual) {
        Path golden = ROOT.resolve(relativePath);
        try {
            if (Boolean.getBoolean("configtrace.updateGolden") || !Files.exists(golden)) {
                Files.writeString(golden, actual, StandardCharsets.UTF_8);
                return;
            }
            assertEquals(read(golden), actual, "Output differs from " + relativePath
                    + ". If the change is intended, run ./gradlew :core:test -PupdateGolden=true and review the diff.");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Reads one file by its path inside the fixtures folder. */
    static String read(String relativePath) {
        return read(ROOT.resolve(relativePath));
    }

    private static String read(Path path) {
        try {
            return Files.readString(path, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
