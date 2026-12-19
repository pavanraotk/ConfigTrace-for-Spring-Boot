package io.github.pavanraotk.configtrace.core.parse;

import io.github.pavanraotk.configtrace.core.KeyNormalizer;
import io.github.pavanraotk.configtrace.core.model.ConfigurationFile;
import io.github.pavanraotk.configtrace.core.model.ConfigurationProperty;
import io.github.pavanraotk.configtrace.core.model.Diagnostic;
import io.github.pavanraotk.configtrace.core.model.SourceLocation;
import io.github.pavanraotk.configtrace.core.model.ValueType;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.snakeyaml.engine.v2.api.LoadSettings;
import org.snakeyaml.engine.v2.api.lowlevel.Compose;
import org.snakeyaml.engine.v2.exceptions.Mark;
import org.snakeyaml.engine.v2.exceptions.MarkedYamlEngineException;
import org.snakeyaml.engine.v2.exceptions.YamlEngineException;
import org.snakeyaml.engine.v2.nodes.MappingNode;
import org.snakeyaml.engine.v2.nodes.Node;
import org.snakeyaml.engine.v2.nodes.NodeTuple;
import org.snakeyaml.engine.v2.nodes.ScalarNode;
import org.snakeyaml.engine.v2.nodes.SequenceNode;
import org.snakeyaml.engine.v2.nodes.Tag;

/**
 * Safe YAML parser that flattens nested mappings into dotted keys (FR-003).
 *
 * <p>Uses SnakeYAML Engine's compose stage only: the document becomes a node tree and no Java
 * objects are ever constructed from it, so YAML-defined object construction cannot run (AT-019).
 * Alias expansion and document size are limited.
 */
public final class YamlFileParser implements ConfigParser {

    private static final int MAX_ALIASES = 50;
    /** ENV_TAG is how SnakeYAML Engine resolves a plain {@code ${...}} scalar; it is kept as text (FR-012). */
    private static final Set<Tag> STANDARD_TAGS =
            Set.of(Tag.STR, Tag.INT, Tag.FLOAT, Tag.BOOL, Tag.NULL, Tag.MAP, Tag.SEQ, Tag.ENV_TAG);

    @Override
    public ParseResult parse(ConfigurationFile file) {
        ParseResult tooLarge = ConfigParser.checkSize(file);
        if (tooLarge != null) {
            return tooLarge;
        }

        LoadSettings settings = LoadSettings.builder()
                .setLabel(file.fileName())
                .setAllowRecursiveKeys(false)
                .setMaxAliasesForCollections(MAX_ALIASES)
                .setCodePointLimit(MAX_CONTENT_LENGTH)
                .build();

        List<Node> documents = new ArrayList<>();
        try {
            for (Node document : new Compose(settings).composeAllFromString(file.content())) {
                documents.add(document);
            }
        } catch (MarkedYamlEngineException e) {
            // Report only the problem description: the snippet may contain sensitive values.
            int line = e.getProblemMark().map(mark -> mark.getLine() + 1).orElse(0);
            return ParseResult.failed(
                    Diagnostic.error(Diagnostic.Code.INVALID_SYNTAX, "Invalid YAML: " + e.getProblem(), file.path(), line));
        } catch (YamlEngineException e) {
            return ParseResult.failed(
                    Diagnostic.error(Diagnostic.Code.INVALID_SYNTAX, "Invalid YAML", file.path(), 0));
        }

        if (documents.isEmpty()) {
            return new ParseResult(
                    List.of(), List.of(Diagnostic.info(Diagnostic.Code.EMPTY_FILE, "File declares no properties", file.path())), true);
        }

        Flattener flattener = new Flattener(file);
        if (documents.size() > 1) {
            flattener.diagnostics.add(Diagnostic.warning(
                    Diagnostic.Code.UNSUPPORTED_FEATURE,
                    "Multi-document YAML files are not supported yet",
                    file.path(),
                    line(documents.get(1))));
            flattener.reliable = false;
        }

        Node root = documents.get(0);
        if (root instanceof MappingNode mapping) {
            flattener.flatten("", mapping);
        } else if (!(root instanceof ScalarNode scalar && scalar.getTag().equals(Tag.NULL))) {
            return ParseResult.failed(Diagnostic.error(
                    Diagnostic.Code.UNSUPPORTED_STRUCTURE, "Top level of the YAML document is not a mapping", file.path(), line(root)));
        }
        return new ParseResult(flattener.properties, flattener.diagnostics, flattener.reliable);
    }

    private static int line(Node node) {
        return node.getStartMark().map(Mark::getLine).map(line -> line + 1).orElse(0);
    }

    private static final class Flattener {
        private final ConfigurationFile file;
        private final List<ConfigurationProperty> properties = new ArrayList<>();
        private final List<Diagnostic> diagnostics = new ArrayList<>();
        private boolean reliable = true;

        Flattener(ConfigurationFile file) {
            this.file = file;
        }

        void flatten(String prefix, MappingNode mapping) {
            for (NodeTuple tuple : mapping.getValue()) {
                Node keyNode = tuple.getKeyNode();
                Node valueNode = tuple.getValueNode();
                int line = line(keyNode);

                if (!(keyNode instanceof ScalarNode keyScalar)) {
                    unsupported("Complex (non-scalar) YAML key", line);
                    continue;
                }
                String segment = keyScalar.getValue();
                if (keyScalar.getTag().equals(Tag.MERGE) || segment.equals("<<")) {
                    unsupported("YAML merge keys (<<) are not supported", line);
                    continue;
                }
                // Same rule as Spring's YamlProcessor: bracketed keys attach without a dot.
                String key = prefix.isEmpty() ? segment : segment.startsWith("[") ? prefix + segment : prefix + "." + segment;

                if (valueNode.getAnchor().isPresent()) {
                    addUnsupported(key, line, "YAML anchors and aliases are not supported");
                } else if (valueNode instanceof MappingNode nested) {
                    if (nested.getValue().isEmpty()) {
                        add(key, "", ValueType.EMPTY, line);
                    } else {
                        flatten(key, nested);
                    }
                } else if (valueNode instanceof SequenceNode) {
                    addUnsupported(key, line, "YAML lists are not supported yet");
                } else if (valueNode instanceof ScalarNode scalar) {
                    Tag tag = scalar.getTag();
                    if (!STANDARD_TAGS.contains(tag)) {
                        addUnsupported(key, line, "Custom YAML tags are not supported");
                    } else if (tag.equals(Tag.NULL)) {
                        add(key, "", ValueType.EMPTY, line);
                    } else {
                        add(key, scalar.getValue(), typeOf(tag), line);
                    }
                }
            }
        }

        private void add(String key, String value, ValueType type, int line) {
            properties.add(new ConfigurationProperty(
                    KeyNormalizer.canonicalize(key), key, value, type, new SourceLocation(file.path(), line)));
        }

        private void addUnsupported(String key, int line, String reason) {
            properties.add(new ConfigurationProperty(
                    KeyNormalizer.canonicalize(key), key, null, ValueType.UNSUPPORTED, new SourceLocation(file.path(), line)));
            diagnostics.add(Diagnostic.warning(Diagnostic.Code.UNSUPPORTED_STRUCTURE, reason + " (" + key + ")", file.path(), line));
        }

        private void unsupported(String reason, int line) {
            diagnostics.add(Diagnostic.warning(Diagnostic.Code.UNSUPPORTED_STRUCTURE, reason, file.path(), line));
            reliable = false;
        }

        private static ValueType typeOf(Tag tag) {
            if (tag.equals(Tag.INT) || tag.equals(Tag.FLOAT)) {
                return ValueType.NUMBER;
            }
            if (tag.equals(Tag.BOOL)) {
                return ValueType.BOOLEAN;
            }
            return ValueType.STRING;
        }
    }
}
