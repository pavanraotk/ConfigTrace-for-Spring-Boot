package io.github.pavanraotk.configtrace.core.parse;

import io.github.pavanraotk.configtrace.core.KeyNormalizer;
import io.github.pavanraotk.configtrace.core.model.ConfigurationFile;
import io.github.pavanraotk.configtrace.core.model.ConfigurationProperty;
import io.github.pavanraotk.configtrace.core.model.Diagnostic;
import io.github.pavanraotk.configtrace.core.model.SourceLocation;
import io.github.pavanraotk.configtrace.core.model.ValueType;
import java.util.ArrayList;
import java.util.List;

/**
 * Origin-aware {@code .properties} parser.
 *
 * <p>Follows the {@link java.util.Properties#load(java.io.Reader)} syntax (comments, line
 * continuations, {@code =}/{@code :}/whitespace separators and escapes) but keeps the line number of
 * every declaration, which {@code java.util.Properties} discards.
 */
public final class PropertiesFileParser implements ConfigParser {

    @Override
    public ParseResult parse(ConfigurationFile file) {
        ParseResult tooLarge = ConfigParser.checkSize(file);
        if (tooLarge != null) {
            return tooLarge;
        }

        List<ConfigurationProperty> properties = new ArrayList<>();
        List<Diagnostic> diagnostics = new ArrayList<>();
        boolean reliable = true;

        String[] lines = file.content().split("\r\n|\r|\n", -1);
        int i = 0;
        while (i < lines.length) {
            int startLine = i + 1;
            String line = stripLeading(lines[i]);
            i++;

            if (line.isEmpty()) {
                continue;
            }
            if (line.charAt(0) == '#' || line.charAt(0) == '!') {
                if (line.equals("#---") || line.equals("!---")) {
                    diagnostics.add(Diagnostic.warning(
                            Diagnostic.Code.UNSUPPORTED_FEATURE,
                            "Multi-document properties files are not supported yet",
                            file.path(),
                            startLine));
                    reliable = false;
                }
                continue;
            }

            StringBuilder logical = new StringBuilder(line);
            while (endsWithContinuation(logical) && i < lines.length) {
                logical.setLength(logical.length() - 1);
                logical.append(stripLeading(lines[i]));
                i++;
            }
            if (endsWithContinuation(logical)) {
                logical.setLength(logical.length() - 1);
            }

            try {
                ConfigurationProperty property = parseLine(logical.toString(), file, startLine);
                if (property != null) {
                    properties.add(property);
                }
            } catch (IllegalArgumentException e) {
                diagnostics.add(Diagnostic.error(Diagnostic.Code.INVALID_SYNTAX, e.getMessage(), file.path(), startLine));
                reliable = false;
            }
        }

        if (properties.isEmpty() && diagnostics.isEmpty()) {
            diagnostics.add(Diagnostic.info(Diagnostic.Code.EMPTY_FILE, "File declares no properties", file.path()));
        }
        return new ParseResult(properties, diagnostics, reliable);
    }

    private static ConfigurationProperty parseLine(String line, ConfigurationFile file, int lineNumber) {
        int keyEnd = 0;
        boolean escaped = false;
        while (keyEnd < line.length()) {
            char c = line.charAt(keyEnd);
            if (escaped) {
                escaped = false;
            } else if (c == '\\') {
                escaped = true;
            } else if (c == '=' || c == ':' || Character.isWhitespace(c)) {
                break;
            }
            keyEnd++;
        }

        int valueStart = keyEnd;
        while (valueStart < line.length() && isBlank(line.charAt(valueStart))) {
            valueStart++;
        }
        if (valueStart < line.length() && (line.charAt(valueStart) == '=' || line.charAt(valueStart) == ':')) {
            valueStart++;
            while (valueStart < line.length() && isBlank(line.charAt(valueStart))) {
                valueStart++;
            }
        }

        String key = unescape(line.substring(0, keyEnd));
        if (key.isEmpty()) {
            throw new IllegalArgumentException("Property declaration has an empty key");
        }
        String value = unescape(line.substring(valueStart));
        ValueType type = value.isEmpty() ? ValueType.EMPTY : ValueType.STRING;
        return new ConfigurationProperty(
                KeyNormalizer.canonicalize(key), key, value, type, new SourceLocation(file.path(), lineNumber));
    }

    private static String unescape(String text) {
        if (text.indexOf('\\') < 0) {
            return text;
        }
        StringBuilder out = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c != '\\' || i + 1 >= text.length()) {
                out.append(c);
                continue;
            }
            char next = text.charAt(++i);
            switch (next) {
                case 't' -> out.append('\t');
                case 'n' -> out.append('\n');
                case 'r' -> out.append('\r');
                case 'f' -> out.append('\f');
                case 'u' -> {
                    if (i + 4 >= text.length()) {
                        throw new IllegalArgumentException("Malformed \\uXXXX escape");
                    }
                    String hex = text.substring(i + 1, i + 5);
                    try {
                        out.append((char) Integer.parseInt(hex, 16));
                    } catch (NumberFormatException e) {
                        throw new IllegalArgumentException("Malformed \\uXXXX escape");
                    }
                    i += 4;
                }
                default -> out.append(next);
            }
        }
        return out.toString();
    }

    private static boolean endsWithContinuation(CharSequence text) {
        int backslashes = 0;
        for (int i = text.length() - 1; i >= 0 && text.charAt(i) == '\\'; i--) {
            backslashes++;
        }
        return backslashes % 2 == 1;
    }

    private static String stripLeading(String line) {
        int i = 0;
        while (i < line.length() && isBlank(line.charAt(i))) {
            i++;
        }
        return line.substring(i);
    }

    private static boolean isBlank(char c) {
        return c == ' ' || c == '\t' || c == '\f';
    }
}
