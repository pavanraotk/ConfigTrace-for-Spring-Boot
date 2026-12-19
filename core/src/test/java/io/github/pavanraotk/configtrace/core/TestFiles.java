package io.github.pavanraotk.configtrace.core;

import io.github.pavanraotk.configtrace.core.model.ConfigurationFile;

/** Builds synthetic configuration files for tests (NFR-005). */
public final class TestFiles {

    private TestFiles() {}

    public static ConfigurationFile file(String name, String content) {
        return ConfigurationFile.fromPath("/project/src/main/resources/" + name, content)
                .orElseThrow(() -> new IllegalArgumentException("Unsupported file name: " + name));
    }
}
