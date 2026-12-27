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

    @Override
    public void addEnchantment(org.domi.furnace.api.internal.CustomEnchantment enchantment) {
        org.domi.furnace.server.loot.PluginEnchantments.add(new BridgedEnchantment(host, enchantment));
    }

    /** 호환 계층의 마법 부여를 서버 형식으로. 전투 효과의 서버 객체는 손잡이·바닐라 모양 값으로 바꿔 넘긴다. */
    private record BridgedEnchantment(Supplier<PluginHost> host, org.domi.furnace.api.internal.CustomEnchantment e)
            implements org.domi.furnace.server.loot.PluginEnchantment {

        @Override public String id() { return e.id(); }
        @Override public int rarity() { return e.rarity(); }
        @Override public int minLevel() { return e.minLevel(); }
        @Override public int maxLevel() { return e.maxLevel(); }
        @Override public int minCost(int level) { return e.minCost(level); }
        @Override public int maxCost(int level) { return e.maxCost(level); }
        @Override public boolean treasure() { return e.treasure(); }
        @Override public boolean curse() { return e.curse(); }
        @Override public boolean tradeable() { return e.tradeable(); }
        @Override public boolean discoverable() { return e.discoverable(); }
        @Override public boolean canEnchant(String item) { return e.canEnchant(item); }
        @Override public boolean isPrimaryItem(String item) { return e.isPrimaryItem(item); }
        @Override public boolean compatibleWith(String other) { return e.compatibleWith(other); }
        @Override public org.domi.furnace.api.text.Text fullName(int level) { return e.fullName(level); }

        @Override
        public float damageBonus(int level, org.domi.furnace.server.entity.MobType type) { return e.damageBonus(level, type.ordinal()); }

        @Override
        public int damageProtection(int level, String damageType, org.domi.furnace.server.entity.Rider causing, org.domi.furnace.server.entity.Rider direct) {
            String type = damageType.indexOf(':') < 0 ? "minecraft:" + damageType : damageType;
            return e.damageProtection(level, new org.domi.furnace.api.internal.EntityOverrides.Hurt(type, 0.0F, handle(causing), handle(direct), null, null));
        }

        @Override
        public void postAttack(org.domi.furnace.server.entity.Targetable user, org.domi.furnace.server.entity.Targetable target, int level) {
            var u = handle(user);
            var t = handle(target);
            if (u != null && t != null) e.postAttack(u, t, level);
        }

        @Override
        public void postHurt(org.domi.furnace.server.entity.Targetable user, org.domi.furnace.server.entity.Targetable attacker, int level) {
            var u = handle(user);
            var a = handle(attacker);
            if (u != null && a != null) e.postHurt(u, a, level);
        }

        /** 근접 공격의 감싼 대상(생물이 아닌 것)은 그 엔티티. 드래곤 몸 조각은 손잡이가 없어 null. */
        private org.domi.furnace.api.entity.Entity handle(Object t) {
            if (t instanceof org.domi.furnace.server.entity.Player p) return host.get().player(p);
            if (t instanceof org.domi.furnace.server.entity.Entity x) return EntityHandle.of(host.get(), x);
            if (t instanceof org.domi.furnace.server.entity.PlayerMelee.Raw r) return EntityHandle.of(host.get(), r.entity());
            if (t instanceof org.domi.furnace.server.entity.EntityTarget w) return EntityHandle.of(host.get(), w.entity());
            return null;
        }
    }
}
