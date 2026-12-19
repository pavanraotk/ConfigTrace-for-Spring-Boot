package io.github.pavanraotk.configtrace.core.model;

/**
 * A single parsed property declaration (FR-003).
 *
 * @param canonicalKey key in relaxed-binding canonical form, used for matching
 * @param originalKey  key exactly as written in the source file
 * @param value        raw value as text; empty for {@link ValueType#EMPTY}, null for {@link ValueType#UNSUPPORTED}
 * @param type         value type
 * @param source       declaration location
 */
public record ConfigurationProperty(
        String canonicalKey, String originalKey, String value, ValueType type, SourceLocation source) {

    public boolean isSupported() {
        return type != ValueType.UNSUPPORTED;
    }
}
