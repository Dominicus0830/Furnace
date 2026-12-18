// 엔티티 종류의 기본 속성(바닐라 DefaultAttributes 의 AttributeSupplier). 값은 바닐라에서 뽑은 표
// entities/default_attributes_<판>.txt(tools/vanilla-extract entity-default-attributes). 서버 몹은 createAttributes 코드로 같은 값을 만든다 —
// 이 표는 플러그인 API(Paper UnsafeValues#getDefaultEntityAttributes)가 엔티티 없이 읽는 쪽이다.
package org.domi.furnace.server.attribute;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.world.entity.ai.attributes.DefaultAttributes")
public final class DefaultAttributes {
    private DefaultAttributes() {}

    private static volatile Map<String, Map<String, Double>> table;

    /** 그 종류("minecraft:pig")의 속성 이름("minecraft:generic.max_health") → 기본값(속성 레지스트리 순, 읽기 전용). 기본 속성이 없는 종류면 null. */
    public static Map<String, Double> of(String entityType) { return table().get(entityType); }

    private static Map<String, Map<String, Double>> table() {
        var t = table;
        if (t != null) return t;
        Map<String, Map<String, Double>> m = new HashMap<>();
        String res = "entities/default_attributes_" + GameVersion.RESOURCE_TAG + ".txt";
        try (var in = DefaultAttributes.class.getClassLoader().getResourceAsStream(res)) {
            if (in == null) throw new IllegalStateException("missing resource " + res);
            var r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            String line;
            while ((line = r.readLine()) != null) {
                if (line.isBlank() || line.startsWith("#")) continue;
                String[] p = line.split(" ");
                m.computeIfAbsent(p[0], k -> new LinkedHashMap<>()).put(p[1], Double.parseDouble(p[2]));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        m.replaceAll((k, v) -> Collections.unmodifiableMap(v));
        return table = Map.copyOf(m);
    }
}
