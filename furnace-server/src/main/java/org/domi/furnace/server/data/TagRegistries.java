// 클라이언트로 태그를 보내는 레지스트리(바닐라 Update Tags 와 같은 13개)와, 엔트리 이름 → 클라이언트 숫자 id.
//  - 내장 레지스트리: registries/builtin-1.21.1.txt (protocol_id 순서)
//  - 동기화되는 동적 레지스트리: registries/1.21.1.txt (Furnace 가 보내는 순서)
package org.domi.furnace.server.data;

import org.domi.furnace.api.GameVersion;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.domi.furnace.server.net.registry.RegistrySet;

public final class TagRegistries {

    /** Update Tags 에 실리는 레지스트리(바닐라 1.21.1 순서와 무관 — 패킷은 레지스트리 키로 구분된다). */
    public static final List<String> SYNCED = List.of(
        "minecraft:banner_pattern", "minecraft:block", "minecraft:cat_variant", "minecraft:damage_type", "minecraft:enchantment",
        "minecraft:entity_type", "minecraft:fluid", "minecraft:game_event", "minecraft:instrument", "minecraft:item",
        "minecraft:painting_variant", "minecraft:point_of_interest_type", "minecraft:worldgen/biome");

    /** 내장 레지스트리 표에서 첫 번호를 알리는 줄의 머리. */
    public static final String FIRST = "# first ";

    private final Map<String, Map<ResourceId, Integer>> ids = new HashMap<>();
    private final RegistrySet dynamic;
    /** 첫 번호가 0 이 아닌 내장 레지스트리(1.20.1 의 상태 효과는 1부터) — 표의 "# first <레지스트리> <번호>" 줄. */
    private final Map<String, Integer> first = new HashMap<>();

    public TagRegistries(RegistrySet dynamic) {
        this.dynamic = dynamic;
        try (InputStream in = org.domi.furnace.server.data.BuiltinResources.stream("registries/builtin-" + GameVersion.RESOURCE_TAG + ".txt")) {
            if (in == null) throw new IllegalStateException("registries/builtin-" + GameVersion.RESOURCE_TAG + ".txt is missing");
            BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            String line;
            while ((line = r.readLine()) != null) {
                if (line.startsWith(FIRST)) {
                    String[] f = line.substring(FIRST.length()).split(" ");
                    first.put(f[0], Integer.parseInt(f[1]));
                    continue;
                }
                if (line.isBlank() || line.startsWith("#")) continue;
                int sp = line.indexOf(' ');
                Map<ResourceId, Integer> m = ids.computeIfAbsent(line.substring(0, sp), k -> new LinkedHashMap<>());
                m.put(ResourceId.parse(line.substring(sp + 1)), firstId(line.substring(0, sp)) + m.size());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        // 동적 레지스트리 전부(태그 동기화 대상 외에도 아이템 컴포넌트 인코딩이 장식 재료·무늬 id 를 쓴다)
        for (String reg : dynamic.registryKeys()) {
            if (ids.containsKey(reg)) continue;
            Map<ResourceId, Integer> m = new LinkedHashMap<>();
            for (String e : dynamic.entries(reg)) m.put(ResourceId.parse(e), m.size());
            ids.put(reg, m);
        }
    }

    /** 이름 → 숫자 id(없으면 null). 늦게 붙은 항목(RegistrySet 늦은 꼬리)은 동적 레지스트리에서 찾는다. */
    public Integer id(String registry, ResourceId element) {
        Map<ResourceId, Integer> m = ids.get(registry);
        Integer i = m == null ? null : m.get(element);
        if (i == null && m != null && RegistrySet.LATE_REGISTRIES.contains(registry)) {
            int late = dynamic.indexOf(registry, element.toString());
            if (late >= m.size()) return late;
        }
        return i;
    }

    /** 늦게 붙을 수 있는 레지스트리의 살아 있는 이름 목록(그 밖이면 null). */
    public List<String> liveEntries(String registry) {
        return RegistrySet.LATE_REGISTRIES.contains(registry) && dynamic.registryKeys().contains(registry) ? dynamic.entries(registry) : null;
    }

    /** 레지스트리의 첫 번호(거의 모두 0). {@link #names} 의 i 번째 이름의 번호는 {@code firstId + i} 다. */
    public int firstId(String registry) { return first.getOrDefault(registry, 0); }

    /** 숫자 id 순서의 엔트리 이름(없는 레지스트리면 빈 목록). */
    public List<ResourceId> names(String registry) {
        Map<ResourceId, Integer> m = ids.get(registry);
        return m == null ? List.of() : List.copyOf(m.keySet());
    }

    /** 켜진 팩들의 태그 전부(레지스트리 → 태그 → 숫자 id 배열). */
    public Map<String, Map<String, int[]>> loadAll(ResourceManager rm) { return loadAll(rm, null, true); }

    /** 위와 같고, 형식 어댑터(editor, 없으면 null)가 태그를 고칠 수 있다. initial: 서버 시작 때 처음 읽는가(아니면 /reload). */
    public Map<String, Map<String, int[]>> loadAll(ResourceManager rm, org.domi.furnace.api.registry.RegistryEditor editor, boolean initial) {
        Map<String, Map<String, int[]>> out = new LinkedHashMap<>();
        for (String reg : SYNCED) out.put(reg, TagLoader.load(rm, reg, e -> id(reg, e), names(reg), editor, initial));
        return out;
    }
}
