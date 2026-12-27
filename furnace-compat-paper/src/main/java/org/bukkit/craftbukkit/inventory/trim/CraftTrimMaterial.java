package org.bukkit.craftbukkit.inventory.trim;

import org.bukkit.NamespacedKey;
import org.bukkit.inventory.meta.trim.TrimMaterial;

/** Paper CraftTrimMaterial: 키마다 한 객체만 만든다({@link org.domi.furnace.compat.paper.TrimRegistry}). */
public final class CraftTrimMaterial implements TrimMaterial {

    private final NamespacedKey key;
    /** 생성자로 받은 NMS 값(키만 받았으면 null — 그때는 서버 레지스트리에서 찾는다). */
    private final net.minecraft.world.item.armortrim.TrimMaterial handle;

    public CraftTrimMaterial(NamespacedKey key) { this(key, null); }

    public CraftTrimMaterial(NamespacedKey key, net.minecraft.world.item.armortrim.TrimMaterial handle) {
        this.key = key;
        this.handle = handle;
    }

    /** Paper {@code getHandle}: 서버 데이터 팩 레지스트리의 NMS 값. */
    public net.minecraft.world.item.armortrim.TrimMaterial getHandle() {
        return handle != null ? handle : (net.minecraft.world.item.armortrim.TrimMaterial) org.domi.furnace.compat.paper.TrimRegistry.nms("minecraft:trim_material", key, "CraftTrimMaterial#getHandle");
    }

    @Override
    public NamespacedKey getKey() { return key; }

    @Override
    public String toString() { return "TrimMaterial{" + key + "}"; }
}
