package org.bukkit.craftbukkit.inventory.trim;

import org.bukkit.NamespacedKey;
import org.bukkit.inventory.meta.trim.TrimPattern;

/** Paper CraftTrimPattern: 키마다 한 객체만 만든다({@link org.domi.furnace.compat.paper.TrimRegistry}). */
public final class CraftTrimPattern implements TrimPattern {

    private final NamespacedKey key;
    /** 생성자로 받은 NMS 값(키만 받았으면 null — 그때는 서버 레지스트리에서 찾는다). */
    private final net.minecraft.world.item.armortrim.TrimPattern handle;

    public CraftTrimPattern(NamespacedKey key) { this(key, null); }

    public CraftTrimPattern(NamespacedKey key, net.minecraft.world.item.armortrim.TrimPattern handle) {
        this.key = key;
        this.handle = handle;
    }

    /** Paper {@code getHandle}: 서버 데이터 팩 레지스트리의 NMS 값. */
    public net.minecraft.world.item.armortrim.TrimPattern getHandle() {
        return handle != null ? handle : (net.minecraft.world.item.armortrim.TrimPattern) org.domi.furnace.compat.paper.TrimRegistry.nms("minecraft:trim_pattern", key, "CraftTrimPattern#getHandle");
    }

    @Override
    public NamespacedKey getKey() { return key; }

    @Override
    public String toString() { return "TrimPattern{" + key + "}"; }
}
