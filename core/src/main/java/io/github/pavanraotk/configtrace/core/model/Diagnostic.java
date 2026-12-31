package io.github.pavanraotk.configtrace.core.model;

/**
 * A parsing problem or analysis limitation (FR-011, FR-012).
 *
 * <p>Messages must never contain property values, which may be sensitive.
 *
 * @param severity severity
 * @param code     machine-readable category
 * @param message  human-readable description, without property values
 * @param filePath affected file, or null if not file-specific
 * @param line     1-based line, or 0 if unknown
 */
public record Diagnostic(Severity severity, Code code, String message, String filePath, int line) {

    public enum Severity {
        INFO,
        WARNING,
        ERROR
    }

    public enum Code {
        INVALID_SYNTAX,
        DUPLICATE_DECLARATION,
        UNREADABLE_FILE,
        MISSING_FILE,
        UNSUPPORTED_FILE_TYPE,
        EMPTY_FILE,
        MISSING_BASE,
        UNSUPPORTED_STRUCTURE,
        UNSUPPORTED_FEATURE,
        AMBIGUOUS_PRECEDENCE,
        FILE_TOO_LARGE,
        UNKNOWN_PROFILE
    }

    public static Diagnostic info(Code code, String message, String filePath) {
        return new Diagnostic(Severity.INFO, code, message, filePath, 0);
    }

    public static Diagnostic warning(Code code, String message, String filePath, int line) {
        return new Diagnostic(Severity.WARNING, code, message, filePath, line);
    }

    public static Diagnostic error(Code code, String message, String filePath, int line) {
        return new Diagnostic(Severity.ERROR, code, message, filePath, line);
    }
}
