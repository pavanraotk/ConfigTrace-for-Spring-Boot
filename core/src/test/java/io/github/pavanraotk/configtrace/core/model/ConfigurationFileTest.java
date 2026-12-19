package io.github.pavanraotk.configtrace.core.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class ConfigurationFileTest { // FR-001, FR-002

    @ParameterizedTest
    @CsvSource({
        "application.yml, , YAML",
        "application.yaml, , YAML",
        "application.properties, , PROPERTIES",
        "application-dev.yml, dev, YAML",
        "application-local-dev.properties, local-dev, PROPERTIES",
        "application-PROD.yaml, PROD, YAML",
    })
    void recognisesSupportedNames(String name, String profile, ConfigFormat format) {
        ConfigurationFile file = ConfigurationFile.fromPath("/a/b/" + name, "").orElseThrow();

        assertEquals(name, file.fileName());
        assertEquals(profile, file.profile());
        assertEquals(format, file.format());
        assertEquals(profile == null, file.isBase());
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "bootstrap.yml", "application.json", "application-.yml", "application.yml.bak",
        "my-application.yml", "application.xml", ".env", "docker-compose.yml",
    })
    void rejectsOtherNames(String name) {
        assertTrue(ConfigurationFile.fromPath("/a/" + name, "").isEmpty());
        assertFalse(ConfigurationFile.isSupportedFileName(name));
    }

    @Test
    void handlesWindowsPaths() {
        ConfigurationFile file = ConfigurationFile.fromPath("C:\\work\\application-dev.yml", "").orElseThrow();

        assertEquals("application-dev.yml", file.fileName());
        assertEquals("dev", file.profile());
    }

    @Test
    void baseHasNoProfile() {
        assertNull(ConfigurationFile.fromPath("application.yml", "").orElseThrow().profile());
    }
}
