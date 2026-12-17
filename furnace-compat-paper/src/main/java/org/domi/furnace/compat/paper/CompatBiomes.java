package org.domi.furnace.compat.paper;

import org.bukkit.NamespacedKey;
import org.bukkit.RegionAccessor;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.generator.CraftLimitedRegion;

/** Paper CraftMagicNumbers#getBiomeKey·setBiomeKey 의 몸통(CraftServer 처럼 Paper 이름 클래스 안에 람다를 늘리지 않으려고 따로 둔다). */
public final class CompatBiomes {

    private CompatBiomes() {}

    /** 그 칸의 바이옴 키. 월드는 바이옴 관리자가 흔든 값(Level.getBiome), 생성 중 영역은 영역이 가진 값. 레지스트리에 없는 키도 그대로 돌려준다. */
    public static NamespacedKey get(RegionAccessor accessor, int x, int y, int z) {
        String key;
        if (accessor instanceof CraftWorld w) key = w.computedBiomeKey(x, y, z);
        else if (accessor instanceof CraftLimitedRegion r) key = r.biomeKey(x, y, z);
        else throw new ClassCastException(accessor.getClass().getName() + " cannot be cast to org.bukkit.craftbukkit.CraftRegionAccessor");
        return NamespacedKey.fromString(key);
    }

    /** 레지스트리에 없는 키면 Paper 처럼 IllegalStateException("Missing key in ResourceKey[...]: ResourceKey[...]"). */
    public static void set(RegionAccessor accessor, int x, int y, int z, NamespacedKey biomeKey) {
        if (!(accessor instanceof org.bukkit.craftbukkit.CraftRegionAccessor)) {
            throw new ClassCastException(accessor.getClass().getName() + " cannot be cast to org.bukkit.craftbukkit.CraftRegionAccessor");
        }
        String key = biomeKey.toString();
        if (!org.domi.furnace.compat.nms.NmsChunks.bridge().biomeKeys().contains(key)) {
            throw new IllegalStateException("Missing key in ResourceKey[minecraft:root / minecraft:worldgen/biome]: ResourceKey[minecraft:worldgen/biome / " + key + "]");
        }
        if (accessor instanceof CraftWorld w) w.setBiomeKey(x, y, z, key);
        else ((CraftLimitedRegion) accessor).setBiomeKey(x, y, z, key);
    }
}
