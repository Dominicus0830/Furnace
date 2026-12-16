// 레지스트리 늦은 쓰기 다리 구현(호환 계층의 NMS MappedRegistry·bindTags 자리). 바이옴은 GameRegistryStore 를 거쳐 RegistrySet 늦은 꼬리에,
// 태그는 LateBiomeTags 에 넣는다.
package org.domi.furnace.server.plugin;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import org.domi.furnace.api.internal.RegistryInternals;
import org.domi.furnace.api.worldgen.BiomeDefinition;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.world.gen.LateBiomeTags;

final class RegistryInternalsImpl implements RegistryInternals {

    private static final String BIOME = GameRegistryStore.BIOME_REGISTRY;

    private final Supplier<PluginHost> host;

    RegistryInternalsImpl(Supplier<PluginHost> host) { this.host = host; }

    private RegistrySet set() {
        PluginHost h = host.get();
        RegistrySet r = h != null && h.core() != null ? h.core().registries() : null;
        return r != null ? r : RegistrySet.current();
    }

    @Override
    public boolean lateRegistrationOpen() { return !set().lateTail().closed(); }

    @Override
    public int registerBiome(String owner, String key, BiomeDefinition definition) {
        PluginHost h = host.get();
        GameRegistryStore store = h != null ? h.pluginsImpl().gameRegistries() : null;
        if (store == null) throw new IllegalStateException("no game registry store");
        return store.registerLateBiome(set(), owner, key, definition);
    }

    @Override
    public List<String> biomes() { return set().entries(BIOME); }

    @Override
    public Map<String, List<String>> biomeTags() {
        Map<String, List<String>> out = new LinkedHashMap<>();
        PluginHost h = host.get();
        var dp = h != null && h.core() != null ? h.core().dataPacks() : null;
        var loot = dp != null && dp.loot() != null ? dp.loot().registries() : null;
        if (loot != null) for (String t : loot.tagNames(BIOME)) out.put(t, loot.tag(BIOME, t));
        for (String t : LateBiomeTags.addedTags()) out.computeIfAbsent(t, k -> LateBiomeTags.apply(k, List.of()));
        return out;
    }

    @Override
    public void setBiomeTag(String tag, List<String> members) {
        String t = tag.startsWith("#") ? tag.substring(1) : tag;
        if (t.indexOf(':') < 0) t = "minecraft:" + t;
        List<String> now = biomeTags().getOrDefault(t, List.of());
        Set<String> want = new LinkedHashSet<>(members);
        for (String b : want) if (!now.contains(b)) LateBiomeTags.add(t, b);
        for (String b : now) if (!want.contains(b)) LateBiomeTags.remove(t, b);
    }
}
