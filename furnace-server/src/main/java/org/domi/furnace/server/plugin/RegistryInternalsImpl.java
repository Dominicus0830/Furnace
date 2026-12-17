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
    public BiomeDefinition biomeDefinition(String key) {
        if (key == null) return null;
        PluginHost h = host.get();
        GameRegistryStore store = h != null ? h.pluginsImpl().gameRegistries() : null;
        var custom = store == null ? null : store.biome(key);
        if (custom != null) return custom.definition();
        try {
            var j = org.domi.furnace.server.world.gen.WorldgenData.load("worldgen/" + org.domi.furnace.api.GameVersion.RESOURCE_TAG).biome(key);
            return j == null ? null : GameRegistryCodec.biomeFromJson(j);
        } catch (RuntimeException unknown) {
            return null;
        }
    }

    @Override
    public List<String> biomes() { return set().entries(BIOME); }

    @Override
    public Map<String, List<String>> biomeTags() {
        Map<String, List<String>> out = new LinkedHashMap<>();
        var regs = new GameRegistriesImpl();   // 상태 없는 보기(태그 표는 서버 전체 하나)
        for (String t : regs.tags(BIOME)) out.put(t, regs.tag(BIOME, t).orElse(List.of()));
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

    /** 리로드 한 번(자원 관리자 하나)의 폴더별 JSON 글. 관리자가 바뀌면 통째로 버린다. */
    private record JsonCache(org.domi.furnace.server.data.ResourceManager rm, java.util.concurrent.ConcurrentHashMap<String, Map<String, String>> byDir) {}

    private volatile JsonCache jsonCache;

    @Override
    public Map<String, String> dataPackJson(String directory) {
        PluginHost h = host.get();
        var packs = h != null && h.core() != null ? h.core().dataPacks() : null;
        var rm = packs == null ? null : packs.resources();
        if (rm == null) return Map.of();
        JsonCache c = jsonCache;
        if (c == null || c.rm() != rm) jsonCache = c = new JsonCache(rm, new java.util.concurrent.ConcurrentHashMap<>());
        return c.byDir().computeIfAbsent(directory, dir -> readJson(rm, dir));
    }

    private static Map<String, String> readJson(org.domi.furnace.server.data.ResourceManager rm, String dir) {
        Map<String, String> out = new LinkedHashMap<>();
        String prefix = dir + "/";
        for (var e : rm.listResources(dir, id -> id.path().endsWith(".json")).entrySet()) {
            var file = e.getKey();
            String id = file.withPath(file.path().substring(prefix.length(), file.path().length() - ".json".length())).toString();
            try (java.io.InputStream in = e.getValue().open().get()) {
                out.put(id, new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8));
            } catch (Exception ex) {
                // 바닐라 scanDirectory 와 같은 줄(읽지 못한 파일은 빼고 계속)
                org.slf4j.LoggerFactory.getLogger(RegistryInternalsImpl.class).error("Couldn't parse data file {} from {}", id, file, ex);
            }
        }
        return java.util.Collections.unmodifiableMap(out);
    }
}
