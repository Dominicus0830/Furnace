// Paper CraftCustomModelDataComponent — minecraft:custom_model_data 컴포넌트 값(수·참거짓·글·색).
package org.bukkit.craftbukkit.inventory.components;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.world.item.component.CustomModelData;
import org.bukkit.Color;
import org.bukkit.configuration.serialization.SerializableAs;
import org.bukkit.inventory.meta.components.CustomModelDataComponent;

@SerializableAs("CustomModelData")
public final class CraftCustomModelDataComponent implements CustomModelDataComponent {

    private CustomModelData handle;

    public CraftCustomModelDataComponent(CustomModelData handle) { this.handle = handle; }

    public CraftCustomModelDataComponent(CraftCustomModelDataComponent other) { this.handle = other.handle; }

    public CraftCustomModelDataComponent(Map<String, Object> map) {
        this.handle = new CustomModelData(list(map, "floats", v -> v instanceof Number n ? n.floatValue() : null), list(map, "flags", v -> v instanceof Boolean b ? b : null),
                list(map, "strings", v -> v instanceof String s ? s : null), list(map, "colors", v -> v instanceof Color c ? (Integer) c.asRGB() : null));
    }

    /** 맵의 목록 칸(없으면 빈 목록). 종류가 다른 값은 거절한다. */
    private static <T> List<T> list(Map<String, Object> map, String key, Function<Object, T> read) {
        Object v = map.get(key);
        if (v == null) return List.of();
        if (!(v instanceof List<?> in)) throw new IllegalArgumentException(key + "(" + v + ") is not a valid " + List.class);
        List<T> out = new ArrayList<>(in.size());
        for (Object o : in) {
            T value = read.apply(o);
            if (value == null) throw new IllegalArgumentException(key + "(" + v + ") has an invalid element " + o);
            out.add(value);
        }
        return out;
    }

    @Override
    public Map<String, Object> serialize() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("floats", getFloats());
        result.put("flags", getFlags());
        result.put("strings", getStrings());
        result.put("colors", getColors());
        return result;
    }

    public CustomModelData getHandle() { return handle; }

    @Override
    public List<Float> getFloats() { return List.copyOf(handle.floats()); }

    @Override
    public void setFloats(List<Float> floats) { handle = new CustomModelData(List.copyOf(floats), handle.flags(), handle.strings(), handle.colors()); }

    @Override
    public List<Boolean> getFlags() { return List.copyOf(handle.flags()); }

    @Override
    public void setFlags(List<Boolean> flags) { handle = new CustomModelData(handle.floats(), List.copyOf(flags), handle.strings(), handle.colors()); }

    @Override
    public List<String> getStrings() { return List.copyOf(handle.strings()); }

    @Override
    public void setStrings(List<String> strings) { handle = new CustomModelData(handle.floats(), handle.flags(), List.copyOf(strings), handle.colors()); }

    @Override
    public List<Color> getColors() { return handle.colors().stream().map(c -> Color.fromRGB(c & 0xFFFFFF)).toList(); }

    @Override
    public void setColors(List<Color> colors) {
        handle = new CustomModelData(handle.floats(), handle.flags(), handle.strings(), colors.stream().map(Color::asRGB).toList());
    }

    @Override
    public boolean equals(Object obj) { return this == obj || obj instanceof CraftCustomModelDataComponent o && handle.equals(o.handle); }

    @Override
    public int hashCode() { return 73 * 7 + handle.hashCode(); }

    @Override
    public String toString() { return "CraftCustomModelDataComponent{handle=" + handle + "}"; }
}
