package io.github.pavanraotk.configtrace.core.parse;

import static io.github.pavanraotk.configtrace.core.TestFiles.file;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.pavanraotk.configtrace.core.model.ConfigurationProperty;
import io.github.pavanraotk.configtrace.core.model.Diagnostic;
import io.github.pavanraotk.configtrace.core.model.ValueType;
import java.util.List;
import org.junit.jupiter.api.Test;

class YamlFileParserTest {

    private final YamlFileParser parser = new YamlFileParser();

    @Test
    void flattensNestedMappings() { // AT-006
        ParseResult result = parser.parse(file("application.yml", """
                payment:
                  api:
                    url: https://example.com
                    timeout: 5000
                """));

        assertTrue(result.reliable());
        List<ConfigurationProperty> properties = result.properties();
        assertEquals("payment.api.url", properties.get(0).canonicalKey());
        assertEquals("https://example.com", properties.get(0).value());
        assertEquals(3, properties.get(0).source().line());
        assertEquals("payment.api.timeout", properties.get(1).canonicalKey());
        assertEquals(ValueType.NUMBER, properties.get(1).type());
    }

    @Test
    void keepsBracketedMapKeysAsWritten() { // AT-027
        ParseResult result = parser.parse(file("application.yml", """
                headers:
                  "[X-Custom-Header]": abc
                """));

        assertEquals("headers[X-Custom-Header]", result.properties().get(0).canonicalKey());
    }

    @Test
    void preservesPlaceholders() { // AT-013
        ParseResult result = parser.parse(file("application.yml", "db:\n  url: ${DATABASE_URL}\n"));

        assertEquals("${DATABASE_URL}", result.properties().get(0).value());
    }

    @Test
    void distinguishesEmptyValue() { // AT-020
        ParseResult result = parser.parse(file("application.yml", "a: ''\nb:\n"));

        assertEquals("", result.properties().get(0).value());
        assertEquals(ValueType.STRING, result.properties().get(0).type());
        assertEquals(ValueType.EMPTY, result.properties().get(1).type());
    }

    @Test
    void marksListsUnsupported() { // AT-018
        ParseResult result = parser.parse(file("application.yml", "hosts:\n  - a\n  - b\n"));

        assertEquals(ValueType.UNSUPPORTED, result.properties().get(0).type());
        assertEquals(Diagnostic.Code.UNSUPPORTED_STRUCTURE, result.diagnostics().get(0).code());
    }

    @Test
    void reportsInvalidSyntax() { // AT-011
        ParseResult result = parser.parse(file("application.yml", "a: b\n  c: d: e\n"));

        assertFalse(result.reliable());
        assertTrue(result.properties().isEmpty());
        assertEquals(Diagnostic.Code.INVALID_SYNTAX, result.diagnostics().get(0).code());
    }

    @Test
    void neverConstructsObjectsFromTags() { // AT-019
        ParseResult result = parser.parse(file("application.yml",
                "evil: !!javax.script.ScriptEngineManager [!!java.net.URLClassLoader [[!!java.net.URL [\"http://x\"]]]]\n"));

        assertEquals(ValueType.UNSUPPORTED, result.properties().get(0).type());
    }

    @Test
    void reportsMultipleDocumentsAsUnsupported() { // AT-022
        ParseResult result = parser.parse(file("application.yml", "a: 1\n---\nspring.config.activate.on-profile: dev\na: 2\n"));

        assertFalse(result.reliable());
        assertEquals(Diagnostic.Code.UNSUPPORTED_FEATURE, result.diagnostics().get(0).code());
    }

    @Test
    void treatsCommentOnlyFileAsEmpty() {
        ParseResult result = parser.parse(file("application.yml", "# nothing\n"));

        assertTrue(result.reliable());
        assertTrue(result.properties().isEmpty());
    }
}
