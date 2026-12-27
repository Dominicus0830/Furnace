package org.bukkit.configuration.file;

import com.google.common.base.Preconditions;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.Reader;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.MemorySection;
import org.bukkit.configuration.serialization.ConfigurationSerialization;
import org.jetbrains.annotations.NotNull;
import org.yaml.snakeyaml.DumperOptions;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.comments.CommentLine;
import org.yaml.snakeyaml.comments.CommentType;
import org.yaml.snakeyaml.error.YAMLException;
import org.yaml.snakeyaml.nodes.AnchorNode;
import org.yaml.snakeyaml.nodes.MappingNode;
import org.yaml.snakeyaml.nodes.Node;
import org.yaml.snakeyaml.nodes.NodeTuple;
import org.yaml.snakeyaml.nodes.ScalarNode;
import org.yaml.snakeyaml.nodes.SequenceNode;
import org.yaml.snakeyaml.nodes.Tag;
import org.yaml.snakeyaml.reader.UnicodeReader;

/**
 * YAML 설정. Paper 와 같은 SnakeYAML 로 읽고 써서 파일의 글자까지 같다(따옴표·줄 접기·앵커·주석).
 * SnakeYAML 객체는 여러 스레드에서 함께 쓸 수 없으므로 읽고 쓸 때마다 새로 만든다(여러 지역 스레드가 같은 설정을 저장해도 된다).
 */
public class YamlConfiguration extends FileConfiguration {

    /** @deprecated 쓰이지 않는다 */
    @Deprecated
    protected static final String COMMENT_PREFIX = "# ";
    /** @deprecated 쓰이지 않는다 */
    @Deprecated
    protected static final String BLANK_CONFIG = "{}\n";

    // Paper 와 같은 이름의 필드: 플러그인(RoseGarden 등)이 리플렉션으로 꺼내 줄 접기·들여쓰기를 바꾼 뒤 저장한다
    private final DumperOptions yamlDumperOptions = new DumperOptions();
    private final LoaderOptions yamlLoaderOptions = new LoaderOptions();

    public YamlConfiguration() {
        yamlDumperOptions.setDefaultFlowStyle(DumperOptions.FlowStyle.BLOCK);
        yamlLoaderOptions.setMaxAliasesForCollections(Integer.MAX_VALUE);
    }

    // ------------------------------------------------------------------ 쓰기

    @NotNull
    @Override
    public String saveToString() {
        YamlConfigurationOptions o = options();
        DumperOptions dump = yamlDumperOptions;   // 들여쓰기·폭·주석은 options() 가 덮고, 나머지는 플러그인이 바꾼 값이 남는다(Paper)
        dump.setIndent(o.indent());
        dump.setWidth(o.width());
        dump.setProcessComments(o.parseComments());
        YamlRepresenter representer = new YamlRepresenter(dump);
        LoaderOptions load = new LoaderOptions();
        // Yaml 생성자는 indicatorIndent >= indent 를 거절하는데 Paper 는 Yaml 을 처음 한 번만 만들어, 플러그인이 뒤에 둘을 같게 바꿔도 저장된다
        Yaml yaml;
        synchronized (dump) {
            int indicator = dump.getIndicatorIndent();
            dump.setIndicatorIndent(0);
            yaml = new Yaml(new YamlConstructor(load), representer, dump, load);   // 이때 representer 에 글자 꼴 등이 채워진다 — 노드보다 먼저
            dump.setIndicatorIndent(indicator);
        }

        MappingNode node = toNode(this, representer);
        List<String> header = new ArrayList<>(o.getHeader());
        if (!header.isEmpty()) header.add(null);   // 머리말과 첫 키 사이의 빈 줄
        node.setBlockComments(toLines(header, CommentType.BLOCK));
        node.setEndComments(toLines(o.getFooter(), CommentType.BLOCK));
        if (node.getValue().isEmpty()) {
            if (node.getBlockComments().isEmpty() && node.getEndComments().isEmpty()) return "";
            node.setFlowStyle(DumperOptions.FlowStyle.FLOW);
        }
        StringWriter out = new StringWriter();
        yaml.serialize(node, out);
        return out.toString();
    }

    private MappingNode toNode(ConfigurationSection section, YamlRepresenter representer) {
        List<NodeTuple> tuples = new ArrayList<>();
        for (Map.Entry<String, Object> e : section.getValues(false).entrySet()) {
            String k = e.getKey();
            Node key = representer.represent(k);
            Node value = e.getValue() instanceof ConfigurationSection child ? toNode(child, representer) : representer.represent(e.getValue());
            key.setBlockComments(toLines(section.getComments(k), CommentType.BLOCK));
            (isCollection(value) ? key : value).setInLineComments(toLines(section.getInlineComments(k), CommentType.IN_LINE));
            tuples.add(new NodeTuple(key, value));
        }
        return new MappingNode(Tag.MAP, tuples, DumperOptions.FlowStyle.BLOCK);
    }

    /** 맵·목록은 값이 다음 줄부터라 줄 끝 주석이 키에 붙는다. */
    private static boolean isCollection(Node n) { return n instanceof MappingNode || n instanceof SequenceNode; }

    /** null 은 빈 줄, 빈 글은 "#" 만 있는 줄. */
    private static List<CommentLine> toLines(List<String> comments, CommentType type) {
        List<CommentLine> out = new ArrayList<>(comments.size());
        for (String c : comments) {
            if (c == null) out.add(new CommentLine(null, null, "", CommentType.BLANK_LINE));
            else out.add(new CommentLine(null, null, c.isEmpty() ? c : " " + c, type));
        }
        return out;
    }

    // ------------------------------------------------------------------ 읽기

    @Override
    public void loadFromString(@NotNull String contents) throws InvalidConfigurationException {
        Preconditions.checkArgument(contents != null, "Contents cannot be null");
        YamlConfigurationOptions o = options();
        LoaderOptions load = yamlLoaderOptions;
        load.setProcessComments(o.parseComments());
        load.setCodePointLimit(o.codePointLimit());
        Reading reading = new Reading(load);
        DumperOptions dump = new DumperOptions();
        Node top;
        try (Reader in = new UnicodeReader(new ByteArrayInputStream(contents.getBytes(StandardCharsets.UTF_8)))) {   // 맨 앞의 BOM 을 버린다
            top = new Yaml(reading, new YamlRepresenter(dump), dump, load).compose(in);
        } catch (IOException | YAMLException e) {
            throw new InvalidConfigurationException(e);
        }
        if (top != null && !(top instanceof MappingNode)) throw new InvalidConfigurationException("Top level is not a Map.");

        this.map.clear();
        if (top instanceof MappingNode node) {
            splitHeader(node);
            o.setHeader(header(fromLines(node.getBlockComments())));
            o.setFooter(fromLines(node.getEndComments()));
            fromNode(node, this, reading, false);
        }
        pendingAliases(reading.unknown);
    }

    /** 읽기 한 번의 상태. 모르는 별칭은 예외 대신 맵으로 두고 적어 둔다 — 클래스가 등록된 뒤 되살린다({@code MemoryConfiguration#reviveLate}). */
    private static final class Reading extends YamlConstructor {

        boolean unknown;

        Reading(LoaderOptions o) { super(o); }

        @Override
        Object unknownType(Map<String, Object> typed, IllegalArgumentException why) {
            unknown = true;
            return typed;
        }
    }

    /** literal: 모르는 별칭의 {@code ==} 구역 안쪽 — 키가 그 클래스의 자료라 구분자로 쪼개지 않는다. */
    private static void fromNode(MappingNode input, ConfigurationSection section, Reading reading, boolean literal) {
        reading.flattenMapping(input);
        for (NodeTuple t : input.getValue()) {
            Node key = t.getKeyNode();
            String k = String.valueOf(reading.construct(key));
            Node value = t.getValueNode();
            while (value instanceof AnchorNode a) value = a.getRealNode();
            List<String> comments = fromLines(key.getBlockComments());
            List<String> inline = fromLines((isCollection(value) ? key : value).getInLineComments());

            Alias alias = value instanceof MappingNode m ? alias(m) : null;
            if (alias == Alias.UNKNOWN) reading.unknown = true;
            boolean asSection = alias == Alias.NONE || alias == Alias.UNKNOWN;
            if (literal) {
                Object v;
                if (asSection) {
                    MemorySection child = literalSection((MemorySection) section, k);
                    fromNode((MappingNode) value, child, reading, true);
                    v = child;
                } else v = reading.construct(value);
                if (v != null) putLiteral((MemorySection) section, k, v, comments, inline);
                continue;
            }
            if (asSection) fromNode((MappingNode) value, section.createSection(k), reading, alias == Alias.UNKNOWN);
            else section.set(k, reading.construct(value));   // 값이 없는 키(lore:)는 null 이라 남지 않는다
            section.setComments(k, comments);
            section.setInlineComments(k, inline);
        }
    }

    private enum Alias { NONE, KNOWN, UNKNOWN }

    private static Alias alias(MappingNode node) {
        for (NodeTuple t : node.getValue()) {
            if (t.getKeyNode() instanceof ScalarNode k && k.getValue().equals(ConfigurationSerialization.SERIALIZED_TYPE_KEY)) {
                return t.getValueNode() instanceof ScalarNode v && ConfigurationSerialization.getClassByAlias(v.getValue()) != null ? Alias.KNOWN : Alias.UNKNOWN;
            }
        }
        return Alias.NONE;
    }

    /** 첫 키 위의 주석을 마지막 빈 줄에서 갈라 앞쪽을 머리말로 옮긴다. */
    private static void splitHeader(MappingNode node) {
        if (node.getBlockComments() != null || node.getValue().isEmpty()) return;
        Node first = node.getValue().get(0).getKeyNode();
        List<CommentLine> lines = first.getBlockComments();
        if (lines == null) return;
        for (int i = lines.size() - 1; i >= 0; i--) {
            if (lines.get(i).getCommentType() != CommentType.BLANK_LINE) continue;
            node.setBlockComments(lines.subList(0, i + 1));
            first.setBlockComments(lines.subList(i + 1, lines.size()));
            return;
        }
    }

    /** 머리말 뒤의 빈 줄 하나와 앞의 빈 줄들을 뗀다. */
    private static List<String> header(List<String> lines) {
        int to = Math.max(0, lines.size() - 1), from = 0;
        while (from < to && lines.get(from) == null) from++;
        return new ArrayList<>(lines.subList(from, to));
    }

    private static List<String> fromLines(List<CommentLine> comments) {
        List<String> out = new ArrayList<>();
        if (comments == null) return out;
        for (CommentLine c : comments) {
            String v = c.getValue();
            if (c.getCommentType() == CommentType.BLANK_LINE) out.add(null);
            else out.add(v.startsWith(" ") ? v.substring(1) : v);
        }
        return out;
    }

    // ------------------------------------------------------------------

    @NotNull
    @Override
    public YamlConfigurationOptions options() {
        if (options == null) options = new YamlConfigurationOptions(this);
        return (YamlConfigurationOptions) options;
    }

    @NotNull
    public static YamlConfiguration loadConfiguration(@NotNull File file) {
        Preconditions.checkArgument(file != null, "File cannot be null");
        YamlConfiguration config = new YamlConfiguration();
        try {
            config.load(file);
        } catch (FileNotFoundException ex) {
            // 파일이 없으면 빈 설정
        } catch (IOException | InvalidConfigurationException ex) {
            log("Cannot load " + file, ex);
        }
        return config;
    }

    @NotNull
    public static YamlConfiguration loadConfiguration(@NotNull Reader reader) {
        Preconditions.checkArgument(reader != null, "Stream cannot be null");
        YamlConfiguration config = new YamlConfiguration();
        try {
            config.load(reader);
        } catch (IOException | InvalidConfigurationException ex) {
            log("Cannot load configuration from stream", ex);
        }
        return config;
    }

    private static void log(String msg, Throwable t) {
        if (Bukkit.getServer() != null) Bukkit.getLogger().log(Level.SEVERE, msg, t);
        else java.util.logging.Logger.getLogger("Bukkit").log(Level.SEVERE, msg, t);
    }
}
