// 이 파일은 tools/compat/gen-bukkit-values.py 가 만든다 — 손으로 고치지 않는다.
// Sound 의 상수 객체(Paper 처럼 Sound 가 인터페이스라 Craft 클래스가 값이다).
package org.bukkit.craftbukkit;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;

public class CraftSound extends io.papermc.paper.util.OldEnumHolderable<Sound, net.minecraft.sounds.SoundEvent> implements Sound {

    private static final Map<String, Sound> BY_NAME = new LinkedHashMap<>();
    private static final Map<NamespacedKey, Sound> BY_KEY = new LinkedHashMap<>();

    private final NamespacedKey key;
    private final String name;
    private final int ordinal;
    private net.minecraft.sounds.SoundEvent handle;

    private CraftSound(NamespacedKey key, net.minecraft.sounds.SoundEvent handle) {
        this.key = key;
        this.handle = handle;
        this.name = key.getKey().toUpperCase(Locale.ROOT).replace('.', '_');
        this.ordinal = BY_NAME.size();
    }

    /** 인터페이스 상수를 만드는 자리(선언 순서대로 한 번씩). */
    public static Sound create(String path) {
        CraftSound value = new CraftSound(NamespacedKey.minecraft(path), null);
        BY_NAME.put(value.name, value);
        BY_KEY.put(value.key, value);
        return value;
    }

    /** 상수는 인터페이스가 초기화될 때 만들어진다. */
    private static void ensureLoaded() {
        try {
            Class.forName("org.bukkit.Sound", true, CraftSound.class.getClassLoader());
        } catch (ClassNotFoundException e) {
            throw new AssertionError(e);
        }
    }

    public static Sound valueOf(String name) {
        ensureLoaded();
        java.util.Objects.requireNonNull(name, "Name is null");
        Sound value = BY_NAME.get(name);
        if (value == null) throw new IllegalArgumentException("No Sound found with the name " + name);
        return value;
    }

    public static Sound[] values() {
        ensureLoaded();
        return BY_NAME.values().toArray(new Sound[0]);
    }

    /** 키로 찾기(없으면 null). */
    public static Sound byKey(NamespacedKey key) {
        ensureLoaded();
        return key == null ? null : BY_KEY.get(key);
    }

    /** ProtocolLib 소리 변환이 찾는 정적 메서드 넷(Paper). 레지스트리에 없으면 NoSuchElementException, null 은 IllegalArgumentException. */
    public static Sound minecraftToBukkit(net.minecraft.sounds.SoundEvent minecraft) {
        if (minecraft == null) throw new IllegalArgumentException();
        net.minecraft.resources.ResourceLocation loc = net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.getResourceKey(minecraft).orElseThrow().location();
        Sound bukkit = byKey(new NamespacedKey(loc.getNamespace(), loc.getPath()));
        if (bukkit == null) throw new IllegalArgumentException();
        return bukkit;
    }

    public static net.minecraft.sounds.SoundEvent bukkitToMinecraft(Sound bukkit) {
        if (bukkit == null) throw new IllegalArgumentException();
        NamespacedKey k = bukkit.getKey();
        return net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT
                .getOptional(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(k.getNamespace(), k.getKey())).orElseThrow();
    }

    public static net.minecraft.core.Holder<net.minecraft.sounds.SoundEvent> bukkitToMinecraftHolder(Sound bukkit) {
        if (bukkit == null) throw new IllegalArgumentException();
        if (net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.wrapAsHolder(bukkitToMinecraft(bukkit))
                instanceof net.minecraft.core.Holder.Reference<net.minecraft.sounds.SoundEvent> holder) return holder;
        throw new IllegalArgumentException("No Reference holder found for " + bukkit
                + ", this can happen if a plugin creates its own sound effect with out properly registering it.");
    }

    public static Sound minecraftHolderToBukkit(net.minecraft.core.Holder<net.minecraft.sounds.SoundEvent> minecraft) {
        if (minecraft == null) throw new IllegalArgumentException();
        return minecraftToBukkit(minecraft.value());
    }

    @Override
    public net.minecraft.sounds.SoundEvent getHandle() {
        if (handle == null) {
            handle = net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT
                    .getOptional(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(key.getNamespace(), key.getKey())).orElseThrow();
        }
        return handle;
    }

    @Override
    public net.minecraft.core.Holder<net.minecraft.sounds.SoundEvent> getHolder() { return net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.wrapAsHolder(getHandle()); }

    @Override
    public NamespacedKey getKey() { return key; }

    @Override
    public String name() { return name; }

    @Override
    public int ordinal() { return ordinal; }

    @Override
    public String toString() { return name; }
}
