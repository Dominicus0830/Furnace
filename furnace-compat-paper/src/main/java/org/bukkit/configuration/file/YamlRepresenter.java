package org.bukkit.configuration.file;

import java.util.LinkedHashMap;
import java.util.Map;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.serialization.ConfigurationSerializable;
import org.bukkit.configuration.serialization.ConfigurationSerialization;
import org.jetbrains.annotations.NotNull;
import org.yaml.snakeyaml.DumperOptions;
import org.yaml.snakeyaml.nodes.Node;
import org.yaml.snakeyaml.representer.Representer;

/** 값 → YAML 노드. 직렬화 객체는 맨 앞이 {@code ==} 별칭인 맵으로, 구역은 맵으로 쓴다. */
public class YamlRepresenter extends Representer {

    /** @deprecated 쓰기 옵션을 넘기는 쪽을 쓴다 */
    @Deprecated
    public YamlRepresenter() { this(new DumperOptions()); }

    public YamlRepresenter(@NotNull DumperOptions options) {
        super(options);
        multiRepresenters.put(ConfigurationSection.class, new SectionMap());
        multiRepresenters.put(ConfigurationSerializable.class, new TypedMap());
        multiRepresenters.remove(Enum.class);   // 열거형은 SnakeYAML 의 기본 꼴(!!클래스)로 쓰지 않는다
    }

    private final class SectionMap extends RepresentMap {

        @Override
        public Node representData(Object data) { return super.representData(((ConfigurationSection) data).getValues(false)); }
    }

    private final class TypedMap extends RepresentMap {

        @Override
        public Node representData(Object data) {
            ConfigurationSerializable c = (ConfigurationSerializable) data;
            Map<String, Object> values = new LinkedHashMap<>();
            values.put(ConfigurationSerialization.SERIALIZED_TYPE_KEY, ConfigurationSerialization.getAlias(c.getClass()));
            values.putAll(c.serialize());
            return super.representData(values);
        }
    }
}
