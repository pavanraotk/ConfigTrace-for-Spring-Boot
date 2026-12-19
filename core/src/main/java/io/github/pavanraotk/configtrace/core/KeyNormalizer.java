package io.github.pavanraotk.configtrace.core;

/**
 * Converts property keys to Spring Boot's relaxed-binding canonical form (FR-003).
 *
 * <ul>
 *   <li>camelCase boundaries become {@code -}: {@code apiUrl} becomes {@code api-url}
 *   <li>{@code _} becomes {@code -}
 *   <li>each segment is lower-cased
 *   <li>bracketed map keys and list indices, such as {@code [X-Custom-Header]}, are kept exactly as written
 * </ul>
 */
public final class KeyNormalizer {

    private KeyNormalizer() {}

    public static String canonicalize(String key) {
        StringBuilder out = new StringBuilder(key.length() + 8);
        char previous = 0;
        int i = 0;
        while (i < key.length()) {
            char c = key.charAt(i);
            if (c == '[') {
                int end = key.indexOf(']', i);
                int stop = end < 0 ? key.length() : end + 1;
                out.append(key, i, stop);
                previous = ']';
                i = stop;
                continue;
            }
            if (c == '_') {
                out.append('-');
            } else if (Character.isUpperCase(c)) {
                if (Character.isLowerCase(previous) || Character.isDigit(previous)) {
                    out.append('-');
                }
                out.append(Character.toLowerCase(c));
            } else {
                out.append(c);
            }
            previous = c;
            i++;
        }
        return out.toString();
    }
}
