// 이 파일은 tools/compat/gen-bukkit-values.py 가 만든다 — 손으로 고치지 않는다.
// Art 의 상수 객체(Paper 처럼 Art 가 인터페이스라 Craft 클래스가 값이다).
package org.bukkit.craftbukkit;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import org.bukkit.NamespacedKey;
import org.bukkit.Art;

public class CraftArt implements Art, org.bukkit.craftbukkit.util.Handleable<net.minecraft.world.entity.decoration.PaintingVariant> {

    private static final Map<String, Art> BY_NAME = new LinkedHashMap<>();
    private static final Map<NamespacedKey, Art> BY_KEY = new LinkedHashMap<>();

    private final NamespacedKey key;
    private final String name;
    private final int ordinal;
    private net.minecraft.world.entity.decoration.PaintingVariant handle;

    public CraftArt(NamespacedKey key, net.minecraft.world.entity.decoration.PaintingVariant handle) {
        this.key = key;
        this.handle = handle;
        this.name = key.getKey().toUpperCase(Locale.ROOT).replace('.', '_');
        this.ordinal = BY_NAME.size();
    }

    /** 인터페이스 상수를 만드는 자리(선언 순서대로 한 번씩). */
    public static Art create(String path) {
        CraftArt value = new CraftArt(NamespacedKey.minecraft(path), null);
        BY_NAME.put(value.name, value);
        BY_KEY.put(value.key, value);
        return value;
    }

    /** 상수는 인터페이스가 초기화될 때 만들어진다. */
    private static void ensureLoaded() {
        try {
            Class.forName("org.bukkit.Art", true, CraftArt.class.getClassLoader());
        } catch (ClassNotFoundException e) {
            throw new AssertionError(e);
        }
    }

    public static Art valueOf(String name) {
        ensureLoaded();
        java.util.Objects.requireNonNull(name, "Name is null");
        Art value = BY_NAME.get(name);
        if (value == null) throw new IllegalArgumentException("No Art found with the name " + name);
        return value;
    }

    public static Art[] values() {
        ensureLoaded();
        return BY_NAME.values().toArray(new Art[0]);
    }

    /** 키로 찾기(없으면 null). */
    public static Art byKey(NamespacedKey key) {
        ensureLoaded();
        return key == null ? null : BY_KEY.get(key);
    }

    /** 가로 블록 수. */
    @Override
    public int getBlockWidth() { return ArtSizes.of(key.getKey())[0]; }

    /** 세로 블록 수. */
    @Override
    public int getBlockHeight() { return ArtSizes.of(key.getKey())[1]; }

    @Override
    @Deprecated
    public int getId() { return ordinal; }

    /** 이름으로 찾기(대소문자·밑줄 무시, 없으면 null). */
    public static Art byName(String name) {
        String n = name.toLowerCase(Locale.ROOT).replace("_", "");
        for (Art a : values()) if (a.getKey().getKey().replace("_", "").equals(n)) return a;
        return null;
    }

    @Override
    public net.minecraft.world.entity.decoration.PaintingVariant getHandle() {
        if (handle == null) {
            throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("CraftArt#getHandle", "not linked to the server registry value yet");
        }
        return handle;
    }

    @Override
    public NamespacedKey getKey() { return key; }

    @Override
    public int compareTo(Art other) { return Integer.compare(ordinal, other.ordinal()); }

    @Override
    public String name() { return name; }

    @Override
    public int ordinal() { return ordinal; }

    @Override
    public String toString() { return name; }
}
