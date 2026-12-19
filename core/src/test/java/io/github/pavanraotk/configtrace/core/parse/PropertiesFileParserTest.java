package io.github.pavanraotk.configtrace.core.parse;

import static io.github.pavanraotk.configtrace.core.TestFiles.file;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.pavanraotk.configtrace.core.model.ConfigurationProperty;
import io.github.pavanraotk.configtrace.core.model.Diagnostic;
import io.github.pavanraotk.configtrace.core.model.ValueType;
import org.junit.jupiter.api.Test;

class PropertiesFileParserTest {

    private final PropertiesFileParser parser = new PropertiesFileParser();

    @Test
    void parsesSeparatorsCommentsAndLineNumbers() {
        ParseResult result = parser.parse(file("application.properties", """
                # comment
                server.port=8080
                ! another comment
                payment.timeout : 5000
                payment.apiUrl https://example.com
                """));

        assertTrue(result.reliable());
        assertEquals(3, result.properties().size());
        ConfigurationProperty url = result.properties().get(2);
        assertEquals("payment.api-url", url.canonicalKey());
        assertEquals("payment.apiUrl", url.originalKey());
        assertEquals("https://example.com", url.value());
        assertEquals(5, url.source().line());
    }

    @Test
    void joinsContinuationLinesAndUnescapes() {
        ParseResult result = parser.parse(file("application.properties", """
                message=Hello \\
                    World\\u0021
                path=C:\\\\temp
                """));

        assertEquals("Hello World!", result.properties().get(0).value());
        assertEquals(1, result.properties().get(0).source().line());
        assertEquals("C:\\temp", result.properties().get(1).value());
        assertEquals(3, result.properties().get(1).source().line());
    }

    @Test
    void distinguishesEmptyValue() {
        ParseResult result = parser.parse(file("application.properties", "feature.flag=\n"));

        assertEquals("", result.properties().get(0).value());
        assertEquals(ValueType.EMPTY, result.properties().get(0).type());
    }

    @Test
    void reportsMultiDocumentFilesAsUnsupported() {
        ParseResult result = parser.parse(file("application.properties", "a=1\n#---\nb=2\n"));

        assertFalse(result.reliable());
        assertEquals(Diagnostic.Code.UNSUPPORTED_FEATURE, result.diagnostics().get(0).code());
    }

    @Test
    void reportsMalformedUnicodeEscape() {
        ParseResult result = parser.parse(file("application.properties", "a=\\u12\n"));

        assertFalse(result.reliable());
        assertEquals(Diagnostic.Code.INVALID_SYNTAX, result.diagnostics().get(0).code());
    }

    @Test
    void reportsEmptyFile() {
        ParseResult result = parser.parse(file("application.properties", "# nothing here\n"));

        assertTrue(result.reliable());
        assertEquals(Diagnostic.Code.EMPTY_FILE, result.diagnostics().get(0).code());
    }
}
