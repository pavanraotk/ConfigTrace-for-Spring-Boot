package io.github.pavanraotk.configtrace.core.model;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A discovered configuration source and its text content (FR-001, FR-002).
 *
 * <p>The core module never reads files itself: callers supply the content, which may come from
 * disk or from an unsaved editor buffer (FR-010).
 *
 * @param path      path used for diagnostics and navigation
 * @param fileName  file name, for example {@code application-dev.yml}
 * @param extension file extension, for example {@code yml}
 * @param profile   profile name, or {@code null} for the base configuration
 * @param format    file format
 * @param content   file content as text
 */
public record ConfigurationFile(
        String path, String fileName, String extension, String profile, ConfigFormat format, String content) {

    public static final List<String> SUPPORTED_EXTENSIONS = List.of("yml", "yaml", "properties");

    private static final Pattern FILE_NAME =
            Pattern.compile("application(?:-([^/\\\\]+))?\\.(yml|yaml|properties)");

    public ConfigurationFile {
        Objects.requireNonNull(path, "path");
        Objects.requireNonNull(fileName, "fileName");
        Objects.requireNonNull(extension, "extension");
        Objects.requireNonNull(format, "format");
        Objects.requireNonNull(content, "content");
    }

    /** Returns true if this file belongs to the base configuration layer. */
    public boolean isBase() {
        return profile == null;
    }

    /**
     * Creates a configuration file if the path's file name follows a supported Spring Boot naming
     * convention, otherwise returns empty.
     */
    public static Optional<ConfigurationFile> fromPath(String path, String content) {
        String fileName = fileNameOf(path);
        Matcher matcher = FILE_NAME.matcher(fileName);
        if (!matcher.matches()) {
            return Optional.empty();
        }
        String extension = matcher.group(2).toLowerCase(Locale.ROOT);
        return Optional.of(new ConfigurationFile(
                path, fileName, extension, matcher.group(1), formatOf(extension), content));
    }

    /**
     * Creates a configuration file for independent comparison (CT-102). Any file name is accepted, as
     * long as the extension is supported, and no profile is derived from it. Otherwise returns empty.
     */
    public static Optional<ConfigurationFile> independent(String path, String content) {
        String fileName = fileNameOf(path);
        String extension = fileName.substring(fileName.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
        if (!isSupportedExtension(extension) || fileName.indexOf('.') < 0) {
            return Optional.empty();
        }
        return Optional.of(new ConfigurationFile(path, fileName, extension, null, formatOf(extension), content));
    }

    /** Returns true for {@code yml}, {@code yaml} and {@code properties}, ignoring case. */
    public static boolean isSupportedExtension(String extension) {
        return extension != null && SUPPORTED_EXTENSIONS.contains(extension.toLowerCase(Locale.ROOT));
    }

    private static ConfigFormat formatOf(String extension) {
        return extension.equals("properties") ? ConfigFormat.PROPERTIES : ConfigFormat.YAML;
    }

    /** Returns true if the file name follows a supported Spring Boot naming convention. */
    public static boolean isSupportedFileName(String fileName) {
        return FILE_NAME.matcher(fileName).matches();
    }

    private static String fileNameOf(String path) {
        int slash = Math.max(path.lastIndexOf('/'), path.lastIndexOf('\\'));
        return path.substring(slash + 1);
    }
}
