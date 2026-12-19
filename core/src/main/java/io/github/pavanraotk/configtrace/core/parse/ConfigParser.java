package io.github.pavanraotk.configtrace.core.parse;

import io.github.pavanraotk.configtrace.core.model.ConfigFormat;
import io.github.pavanraotk.configtrace.core.model.ConfigurationFile;
import io.github.pavanraotk.configtrace.core.model.Diagnostic;

/** Parses one configuration file into flattened property declarations (FR-003). */
public interface ConfigParser {

    /** Maximum file size, in characters, that will be parsed (FR-011, NFR-002). */
    int MAX_CONTENT_LENGTH = 2 * 1024 * 1024;

    ParseResult parse(ConfigurationFile file);

    /** Returns the parser for the file's format. */
    static ConfigParser forFormat(ConfigFormat format) {
        return switch (format) {
            case PROPERTIES -> new PropertiesFileParser();
            case YAML -> new YamlFileParser();
        };
    }

    /** Returns a failure result if the file exceeds the size limit, otherwise null. */
    static ParseResult checkSize(ConfigurationFile file) {
        if (file.content().length() > MAX_CONTENT_LENGTH) {
            return ParseResult.failed(Diagnostic.error(
                    Diagnostic.Code.FILE_TOO_LARGE,
                    "File exceeds the " + (MAX_CONTENT_LENGTH / 1024) + " KB safety limit and was not analysed",
                    file.path(),
                    0));
        }
        return null;
    }
}
