// 바닐라 1.20.1 StatePropertiesPredicate — 속성 이름 → 정확한 값 또는 {min?, max?}.
// 범위는 글자가 아니라 속성 값의 순서로 견주고, 그 속성에 없는 값이 적혀 있으면 맞지 않는다.
package org.domi.furnace.server.loot;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.world.BlockRegistry;

@VanillaPort("net.minecraft.advancements.critereon.StatePropertiesPredicate")
public final class StateProperties {

    public static final StateProperties ANY = new StateProperties(List.of());

    /** exact 면 min 이 그 값이다(ExactPropertyMatcher), 아니면 범위(RangedPropertyMatcher). */
    private record Matcher(String name, boolean exact, String min, String max) {}

    private final List<Matcher> properties;

    private StateProperties(List<Matcher> properties) { this.properties = properties; }

    public static StateProperties parse(JsonElement e) {
        if (LootJson.absent(e)) return ANY;
        List<Matcher> out = new ArrayList<>();
        for (var p : LootJson.object(e, "properties").entrySet()) {
            JsonElement v = p.getValue();
            if (v.isJsonPrimitive()) {
                out.add(new Matcher(p.getKey(), true, v.getAsString(), null));
                continue;
            }
            JsonObject r = LootJson.object(v, "value");
            String min = LootJson.absent(r.get("min")) ? null : r.get("min").getAsString();
            String max = LootJson.absent(r.get("max")) ? null : r.get("max").getAsString();
            boolean same = min != null && min.equals(max);
            out.add(new Matcher(p.getKey(), same, min, same ? null : max));
        }
        return new StateProperties(List.copyOf(out));
    }

    /** checkState: 블록에 없는 속성을 적었으면 읽기 오류. */
    public StateProperties check(String block) {
        for (Matcher m : properties) {
            if (!values(block).containsKey(m.name())) throw new LootParseException("Block " + block + " has no property " + m.name());
        }
        return this;
    }

    public boolean matches(LootBlockState state) { return matches(state, properties.isEmpty() ? Map.of() : values(state.block())); }

    /** 유체 상태와 견준다(블록과 이름이 같은 water·lava 가 있어 따로 둔다). */
    public boolean matchesFluid(LootBlockState fluid) { return matches(fluid, FLUID); }

    private boolean matches(LootBlockState state, Map<String, List<String>> possible) {
        for (Matcher m : properties) {
            String actual = state.properties().get(m.name());
            if (actual == null) return false;
            List<String> values = possible.get(m.name());
            if (values == null) return false;
            int now = values.indexOf(actual);
            if (m.exact()) {
                if (now != index(values, m.min())) return false;
                continue;
            }
            if (m.min() != null) {
                int at = index(values, m.min());
                if (at < 0 || now < at) return false;
            }
            if (m.max() != null) {
                int at = index(values, m.max());
                if (at < 0 || now > at) return false;
            }
        }
        return true;
    }

    /** Property.getValue(글자): 정수 속성은 수로 읽어("03" = 3) 찾는다. 없는 값은 -1. */
    private static int index(List<String> values, String want) {
        int i = values.indexOf(want);
        if (i >= 0 || !isInt(values.get(0))) return i;
        try {
            return values.indexOf(Integer.toString(Integer.parseInt(want)));
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private static boolean isInt(String s) { return Character.isDigit(s.charAt(0)); }

    // ------------------------------------------------------------------ 속성마다 가질 수 있는 값(작은 것부터)

    /** 유체 상태의 속성(FlowingFluid.FALLING, 흐르는 것의 LEVEL). */
    private static final Map<String, List<String>> FLUID = Map.of("falling", List.of("false", "true"),
            "level", List.of("1", "2", "3", "4", "5", "6", "7", "8"));

    private static final List<String> DIRECTIONS = List.of("down", "up", "north", "south", "west", "east");

    private static final Map<String, Map<String, List<String>>> VALUES = new ConcurrentHashMap<>();

    private static Map<String, List<String>> values(String block) {
        return VALUES.computeIfAbsent(block, StateProperties::readValues);
    }

    private static Map<String, List<String>> readValues(String block) {
        BlockRegistry blocks = BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt");
        Map<String, Set<String>> seen = new LinkedHashMap<>();
        // 상태 번호는 값 목록 순서로 매겨져, 번호 순서로 처음 나오는 차례가 값의 차례다
        for (int id : new TreeSet<>(blocks.stateIdsForBlock(block))) {
            String key = blocks.canonicalKeyOf(id);
            if (key == null) continue;
            LootBlockState.parse(key).properties().forEach((k, v) -> seen.computeIfAbsent(k, x -> new LinkedHashSet<>()).add(v));
        }
        Map<String, List<String>> out = new LinkedHashMap<>();
        seen.forEach((k, v) -> out.put(k, ordered(v)));
        return out;
    }

    /** 값의 크기 차례: 정수는 수, 참·거짓은 false 가 먼저, 방향은 Direction 차례(목록 차례와 다르다), 나머지는 목록 차례 그대로. */
    private static List<String> ordered(Set<String> values) {
        List<String> l = new ArrayList<>(values);
        if (isInt(l.get(0))) l.sort(java.util.Comparator.comparingInt(Integer::parseInt));
        else if (l.contains("true")) l.sort(null);
        else if (DIRECTIONS.containsAll(l)) l.sort(java.util.Comparator.comparingInt(DIRECTIONS::indexOf));
        return List.copyOf(l);
    }
}
