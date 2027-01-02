// 이 파일은 tools/compat/gen-bukkit-values.py 가 만든다 — 손으로 고치지 않는다.
// Biome 의 상수 객체(Paper 처럼 Biome 가 인터페이스라 Craft 클래스가 값이다).
package org.bukkit.craftbukkit.block;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Biome;

public class CraftBiome extends io.papermc.paper.util.OldEnumHolderable<Biome, net.minecraft.world.level.biome.Biome> implements Biome {

    private static final Map<String, Biome> BY_NAME = new LinkedHashMap<>();
    private static final Map<NamespacedKey, Biome> BY_KEY = new LinkedHashMap<>();

    private final NamespacedKey key;
    private final String name;
    private final int ordinal;
    private net.minecraft.world.level.biome.Biome handle;

    private CraftBiome(NamespacedKey key, net.minecraft.world.level.biome.Biome handle) {
        this.key = key;
        this.handle = handle;
        this.name = key.getKey().toUpperCase(Locale.ROOT).replace('.', '_');
        this.ordinal = BY_NAME.size();
    }

    /** 인터페이스 상수를 만드는 자리(선언 순서대로 한 번씩). */
    public static Biome create(String path) {
        CraftBiome value = new CraftBiome(NamespacedKey.minecraft(path), null);
        BY_NAME.put(value.name, value);
        BY_KEY.put(value.key, value);
        return value;
    }

    /** 상수는 인터페이스가 초기화될 때 만들어진다. */
    private static void ensureLoaded() {
        try {
            Class.forName("org.bukkit.block.Biome", true, CraftBiome.class.getClassLoader());
        } catch (ClassNotFoundException e) {
            throw new AssertionError(e);
        }
    }

    public static Biome valueOf(String name) {
        ensureLoaded();
        java.util.Objects.requireNonNull(name, "Name is null");
        Biome value = BY_NAME.get(name);
        if (value == null) throw new IllegalArgumentException("No Biome found with the name " + name);
        return value;
    }

    public static Biome[] values() {
        ensureLoaded();
        return BY_NAME.values().toArray(new Biome[0]);
    }

    /** 키로 찾기(없으면 null). */
    public static Biome byKey(NamespacedKey key) {
        ensureLoaded();
        return key == null ? null : BY_KEY.get(key);
    }

    @Override
    public net.minecraft.world.level.biome.Biome getHandle() {
        if (handle == null) {
            throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("CraftBiome#getHandle", "not linked to the server registry value yet");
        }
        return handle;
    }

    @Override
    public net.minecraft.core.Holder<net.minecraft.world.level.biome.Biome> getHolder() { return net.minecraft.core.Holder.direct(getHandle()); }

    @Override
    public NamespacedKey getKey() { return key; }

    @Override
    public String name() { return name; }

    @Override
    public int ordinal() { return ordinal; }

    @Override
    public String toString() { return name; }
}
