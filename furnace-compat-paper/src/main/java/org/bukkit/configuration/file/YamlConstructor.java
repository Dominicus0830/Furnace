package org.bukkit.configuration.file;

import java.util.LinkedHashMap;
import java.util.Map;
import org.bukkit.configuration.serialization.ConfigurationSerialization;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.constructor.SafeConstructor;
import org.yaml.snakeyaml.error.YAMLException;
import org.yaml.snakeyaml.nodes.MappingNode;
import org.yaml.snakeyaml.nodes.Node;
import org.yaml.snakeyaml.nodes.Tag;

/** YAML 노드 → 값. {@code ==} 키가 있는 맵은 직렬화 객체로 되살린다. */
public class YamlConstructor extends SafeConstructor {

    /** @deprecated 읽기 옵션을 넘기는 쪽을 쓴다 */
    @Deprecated
    public YamlConstructor() { this(new LoaderOptions()); }

    public YamlConstructor(@NotNull LoaderOptions loaderOptions) {
        super(loaderOptions);
        yamlConstructors.put(Tag.MAP, new TypedMap());
    }

    @Override
    public void flattenMapping(@NotNull MappingNode node) { super.flattenMapping(node); }

    @Nullable
    public Object construct(@NotNull Node node) { return constructObject(node); }

    /** 별칭을 모르는 {@code ==} 맵(안쪽은 이미 되살렸다). 기본은 Paper 처럼 예외 — {@link YamlConfiguration} 은 맵으로 둔다. */
    Object unknownType(Map<String, Object> typed, IllegalArgumentException why) { throw new YAMLException("Could not deserialize object", why); }

    private final class TypedMap extends ConstructYamlMap {

        @Override
        public Object construct(Node node) {
            if (node.isTwoStepsConstruction()) throw new YAMLException("Unexpected referential mapping structure. Node: " + node);
            Map<?, ?> raw = (Map<?, ?>) super.construct(node);
            if (!raw.containsKey(ConfigurationSerialization.SERIALIZED_TYPE_KEY)) return raw;
            Map<String, Object> typed = new LinkedHashMap<>(raw.size());
            for (Map.Entry<?, ?> e : raw.entrySet()) typed.put(e.getKey().toString(), e.getValue());
            try {
                return ConfigurationSerialization.deserializeObject(typed);
            } catch (IllegalArgumentException e) {
                return unknownType(typed, e);
            }
        }

        @Override
        public void construct2ndStep(Node node, Object object) { throw new YAMLException("Unexpected referential mapping structure. Node: " + node); }
    }
}
