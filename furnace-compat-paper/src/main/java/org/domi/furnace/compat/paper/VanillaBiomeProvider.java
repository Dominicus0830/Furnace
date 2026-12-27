// Paper World#vanillaBiomeProvider: 플러그인이 바꾸기 전의 바닐라 바이옴 원천을 BiomeProvider 로 감싼다. 월드가 생기기 전에 받아 두는
// 생성기도 있어 월드는 처음 물을 때 이름으로 찾는다.
package org.domi.furnace.compat.paper;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.block.Biome;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.generator.WorldInfo;
import org.domi.furnace.compat.nms.NmsChunks;

public final class VanillaBiomeProvider extends BiomeProvider {

    private final String worldName;

    public VanillaBiomeProvider(String worldName) { this.worldName = worldName; }

    private org.domi.furnace.api.world.World world() {
        if (org.bukkit.Bukkit.getWorld(worldName) instanceof CraftWorld w) return w.furnaceHandle();
        throw new IllegalStateException("vanilla biome provider: world " + worldName + " is not created yet");
    }

    private static Biome biome(String key) {
        Biome b = org.bukkit.Registry.BIOME.get(org.bukkit.NamespacedKey.fromString(key));
        return b != null ? b : Biome.CUSTOM;
    }

    @Override
    public Biome getBiome(WorldInfo worldInfo, int x, int y, int z) {
        var bridge = NmsChunks.bridge();
        return biome(bridge.biomeKeys().get(bridge.vanillaNoiseBiome(world(), x >> 2, y >> 2, z >> 2)));
    }

    @Override
    public List<Biome> getBiomes(WorldInfo worldInfo) {
        var bridge = NmsChunks.bridge();
        List<String> keys = bridge.biomeKeys();
        List<Biome> out = new ArrayList<>();
        for (int id : bridge.vanillaBiomeIds(world())) out.add(biome(keys.get(id)));
        return out;
    }
}
