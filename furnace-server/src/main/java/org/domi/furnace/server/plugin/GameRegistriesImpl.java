// Furnace.gameRegistries(): 시작 때 고정된 동기화 레지스트리 보기 + 마법부여 끄기(EnchantmentToggles, 플러그인 이름 몫).
package org.domi.furnace.server.plugin;

import org.domi.furnace.server.world.gen.LateBiomeTags;

import org.domi.furnace.api.GameVersion;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.registry.GameRegistries;
import org.domi.furnace.server.data.DynamicRegistries;
import org.domi.furnace.server.loot.EnchantmentToggles;
import org.domi.furnace.server.net.registry.RegistrySet;

final class GameRegistriesImpl implements GameRegistries {

    @Override
    public List<org.domi.furnace.api.item.AttributeModifiers.Entry> defaultItemAttributeModifiers(String item) {
        Integer id = item == null ? null : org.domi.furnace.server.item.ItemContext.id("minecraft:item", normalize(item));
        if (id == null || id <= 0) return List.of();
        var out = new java.util.ArrayList<org.domi.furnace.api.item.AttributeModifiers.Entry>();
        for (var e : org.domi.furnace.server.item.ItemTools.attributeEntries(new org.domi.furnace.server.entity.ItemStack(id, 1))) {
            out.add(new org.domi.furnace.api.item.AttributeModifiers.Entry(e.type(), e.id(), e.amount(),
                    org.domi.furnace.api.item.AttributeModifiers.Operation.byId(e.operation()), e.slot()));
        }
        return out;
    }

    @Override
    public String defaultItemRarity(String item) {
        Integer id = item == null ? null : org.domi.furnace.server.item.ItemContext.id("minecraft:item", normalize(item));
        if (id == null || id <= 0) return null;
        return org.domi.furnace.server.item.ItemTools.component(new org.domi.furnace.server.entity.ItemStack(id, 1), "minecraft:rarity") instanceof String r ? r : null;
    }

    @Override
    public List<org.domi.furnace.api.registry.EffectAttributeModifier> mobEffectAttributeModifiers(String effect) {
        var e = effect == null ? null : org.domi.furnace.server.effect.MobEffect.byName(normalize(effect));
        if (e == null) return List.of();
        var out = new java.util.ArrayList<org.domi.furnace.api.registry.EffectAttributeModifier>();
        for (Object[] m : e.attributeModifiers()) {
            out.add(new org.domi.furnace.api.registry.EffectAttributeModifier((String) m[0], (String) m[1], ((Number) m[2]).doubleValue(), (Integer) m[3]));
        }
        return List.copyOf(out);
    }

    @Override
    public List<String> entries(String registry) { return List.copyOf(RegistrySet.current().entries(normalize(registry))); }

    @Override
    public List<String> builtIn(String registry) { return BuiltIn.TABLE.getOrDefault(normalize(registry), List.of()); }

    @Override
    public java.util.Map<String, Double> defaultEntityAttributes(String entityType) {
        return entityType == null ? null : org.domi.furnace.server.attribute.DefaultAttributes.of(normalize(entityType));
    }

    @Override
    public java.util.Map<String, String> worldgen(String registry) {
        return org.domi.furnace.server.world.gen.WorldgenIndex.entries(normalize(registry));
    }

    @Override
    public Optional<String> worldgenJson(String registry, String id) {
        return Optional.ofNullable(org.domi.furnace.server.world.gen.WorldgenIndex.json(normalize(registry), id == null ? null : normalize(id)));
    }

    @Override
    public Optional<org.domi.furnace.api.registry.WolfVariant> wolfVariant(String key) {
        return Optional.ofNullable(org.domi.furnace.server.entity.Wolf.definition(normalize(key)));
    }

    @Override
    public Optional<org.domi.furnace.api.registry.PaintingVariant> paintingVariant(String key) {
        return Optional.ofNullable(org.domi.furnace.server.entity.Painting.definition(normalize(key)));
    }

    @Override
    public Optional<org.domi.furnace.api.registry.DamageType> damageType(String key) {
        var t = org.domi.furnace.server.entity.damage.DamageType.find(normalize(key));
        if (t == null) return Optional.empty();
        java.util.Locale r = java.util.Locale.ROOT;
        return Optional.of(new org.domi.furnace.api.registry.DamageType(t.msgId(), t.scaling().name().toLowerCase(r), t.exhaustion(),
                t.effects().name().toLowerCase(r), t.deathMessageType().name().toLowerCase(r)));
    }

    @Override
    public Optional<org.domi.furnace.api.registry.EnchantmentDefinition> enchantment(String key) {
        DynamicRegistries d = DynamicRegistries.current();
        var json = d == null ? null : d.definition(ENCHANTMENT, normalize(key));
        return json == null ? Optional.empty() : Optional.of(GameRegistryHooks.enchantmentDefinition(json));
    }

    @Override
    public Optional<String> definitionJson(String registry, String key) {
        DynamicRegistries d = DynamicRegistries.current();
        var json = d == null ? null : d.definition(normalize(registry), normalize(key));
        return json == null ? Optional.empty() : Optional.of(json.toString());
    }

    private static final String BIOME = "minecraft:worldgen/biome";

    @Override
    public Set<String> tags(String registry) {
        String reg = normalize(registry);
        var byTag = TagView.current().names.get(reg);
        Set<String> base = byTag == null ? Set.of() : byTag.keySet();
        if (!reg.equals(BIOME) || !LateBiomeTags.any()) return base;
        java.util.LinkedHashSet<String> all = new java.util.LinkedHashSet<>(base);
        all.addAll(LateBiomeTags.addedTags());   // 시작 뒤 플러그인이 만든 바이옴 태그
        return java.util.Collections.unmodifiableSet(all);
    }

    @Override
    public java.util.Map<String, java.util.Map<String, int[]>> networkTags() {
        var set = currentTags();
        var out = new java.util.LinkedHashMap<String, java.util.Map<String, int[]>>();
        for (String reg : set.registries()) {
            var tags = new java.util.LinkedHashMap<String, int[]>();
            for (var e : set.tagsOf(reg).entrySet()) tags.put(e.getKey(), e.getValue().clone());
            out.put(reg, java.util.Collections.unmodifiableMap(tags));
        }
        return java.util.Collections.unmodifiableMap(out);
    }

    @Override
    public Optional<List<String>> tag(String registry, String tag) {
        String reg = normalize(registry), t = normalize(tag);
        var byTag = TagView.current().names.get(reg);
        List<String> base = byTag == null ? null : byTag.get(t);
        if (!reg.equals(BIOME) || !LateBiomeTags.any()) return Optional.ofNullable(base);
        if (base == null && !LateBiomeTags.addedTags().contains(t)) return Optional.empty();
        return Optional.of(LateBiomeTags.apply(t, base == null ? List.of() : base));
    }

    @Override
    public boolean isTagged(String registry, String tag, String entry) {
        String reg = normalize(registry);
        if (reg.equals(BIOME) && LateBiomeTags.any()) return tag(reg, tag).map(l -> l.contains(normalize(entry))).orElse(false);
        var byTag = TagView.current().members.get(reg);
        if (byTag == null) return false;
        var members = byTag.get(normalize(tag));
        if (members == null) return false;
        int id = idOf(reg, normalize(entry));
        return id >= 0 && members.get(id);
    }

    /**
     * 태그 표 하나에서 한 번 만든 보기: 레지스트리 → 태그 → 항목 이름 목록(같은 표면 같은 목록 객체 — 호환 shim 이 이것으로 다시 만들지 판단)과 번호 집합.
     * 데이터 팩 리로드로 표가 바뀌면 다음 물음에서 다시 만든다.
     */
    private static final class TagView {
        private static volatile TagView last;

        final org.domi.furnace.server.net.registry.TagSet set;
        final java.util.Map<String, java.util.Map<String, List<String>>> names = new java.util.HashMap<>();
        final java.util.Map<String, java.util.Map<String, java.util.BitSet>> members = new java.util.HashMap<>();

        private TagView(org.domi.furnace.server.net.registry.TagSet set) {
            this.set = set;
            for (String reg : set.registries()) {
                List<String> entryNames = names(reg);
                var n = new java.util.LinkedHashMap<String, List<String>>();
                var m = new java.util.HashMap<String, java.util.BitSet>();
                for (var e : set.tagsOf(reg).entrySet()) {
                    List<String> out = new java.util.ArrayList<>(e.getValue().length);
                    java.util.BitSet bits = new java.util.BitSet();
                    for (int id : e.getValue()) {
                        if (id >= 0 && id < entryNames.size()) out.add(entryNames.get(id));
                        if (id >= 0) bits.set(id);
                    }
                    n.put(e.getKey(), List.copyOf(out));
                    m.put(e.getKey(), bits);
                }
                names.put(reg, java.util.Collections.unmodifiableMap(n));
                members.put(reg, m);
            }
        }

        static TagView current() {
            var t = currentTags();
            TagView v = last;
            if (v == null || v.set != t) last = v = new TagView(t);
            return v;
        }
    }

    /** 데이터 팩 관리자가 건 태그, 없으면(시험 서버처럼 데이터 팩을 안 거는 경우) 바닐라 1.21.1 태그 — 다른 서버 부품(ItemTags·EntityTypeTags)과 같은 바탕. */
    private static org.domi.furnace.server.net.registry.TagSet currentTags() {
        return org.domi.furnace.server.item.ItemContext.gameplayTags();
    }

    /** 태그 숫자 id 의 이름표: 내장 레지스트리면 내장 목록, 아니면 동기화 레지스트리(태그 번호는 TagRegistries 와 같은 순서). */
    private static List<String> names(String reg) {
        List<String> b = BuiltIn.TABLE.get(reg);
        return b != null ? b : RegistrySet.current().entries(reg);
    }

    private static int idOf(String reg, String entry) {
        var idx = BuiltIn.INDEX.get(reg);
        if (idx != null) return idx.getOrDefault(entry, -1);
        return RegistrySet.current().entries(reg).indexOf(entry);
    }

    /** registries/builtin-1.21.10.txt(바닐라 reports/registries.json 의 protocol_id 순). 처음 쓸 때 한 번 읽는다. */
    private static final class BuiltIn {
        static final java.util.Map<String, List<String>> TABLE = load();
        static final java.util.Map<String, java.util.Map<String, Integer>> INDEX = index();

        private static java.util.Map<String, java.util.Map<String, Integer>> index() {
            var out = new java.util.HashMap<String, java.util.Map<String, Integer>>();
            for (var e : TABLE.entrySet()) {
                var m = new java.util.HashMap<String, Integer>();
                for (int i = 0; i < e.getValue().size(); i++) m.put(e.getValue().get(i), i);
                out.put(e.getKey(), java.util.Map.copyOf(m));
            }
            return java.util.Map.copyOf(out);
        }

        private static java.util.Map<String, List<String>> load() {
            var out = new java.util.LinkedHashMap<String, java.util.List<String>>();
            try (var in = org.domi.furnace.server.data.BuiltinResources.stream("registries/builtin-" + GameVersion.RESOURCE_TAG + ".txt")) {
                if (in == null) throw new IllegalStateException("registries/builtin-" + GameVersion.RESOURCE_TAG + ".txt is missing");
                var r = new java.io.BufferedReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8));
                String line;
                while ((line = r.readLine()) != null) {
                    if (line.isBlank() || line.startsWith("#")) continue;
                    int sp = line.indexOf(' ');
                    out.computeIfAbsent(line.substring(0, sp), k -> new java.util.ArrayList<>()).add(line.substring(sp + 1));
                }
            } catch (java.io.IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
            // 블록 엔티티 종류는 reports/registries.json 에 없어 코드 표(1.21.1 등록 순서)를 쓴다 — 패킷 코덱과 같은 표
            out.putIfAbsent("minecraft:block_entity_type", List.of(org.domi.furnace.server.block.entity.BlockEntity.TYPES));
            out.replaceAll((k, v) -> List.copyOf(v));
            return java.util.Map.copyOf(out);
        }
    }

    @Override
    public int fuelBurnTime(String item) {
        int id = idOf("minecraft:item", normalize(item));
        if (id <= 0) return 0;   // 없는 아이템·공기
        return org.domi.furnace.server.item.FuelRegistry.burnTime(new org.domi.furnace.server.entity.ItemStack(id, 1));
    }

    @Override
    public float biomeTemperature(String biome, int x, int y, int z) {
        return org.domi.furnace.server.world.BiomeWeather.of(biome == null ? null : normalize(biome)).temperatureAt(x, y, z, 63);   // 월드 없이 부르는 API — 오버월드 해수면
    }

    @Override
    public float biomeDownfall(String biome) { return org.domi.furnace.server.world.BiomeWeather.of(biome == null ? null : normalize(biome)).downfall(); }

    @Override
    public float compostChance(String item) {
        int id = idOf("minecraft:item", normalize(item));
        return id <= 0 ? -1F : org.domi.furnace.server.block.types.ComposterBlock.compostChance(id);
    }

    @Override
    public boolean isValidRepairItem(String tool, String repair) {
        int t = idOf("minecraft:item", normalize(tool)), r = idOf("minecraft:item", normalize(repair));
        if (t <= 0 || r <= 0) return false;
        return org.domi.furnace.server.item.ItemTools.isValidRepairItem(
                new org.domi.furnace.server.entity.ItemStack(t, 1), new org.domi.furnace.server.entity.ItemStack(r, 1));
    }

    @Override
    public int mobEffectColor(String effect) {
        var e = effect == null ? null : org.domi.furnace.server.effect.MobEffect.byName(normalize(effect));
        return e == null ? -1 : e.color() & 0xFFFFFF;
    }

    @Override
    public int spawnEggColor(String entityType, int layer) {
        return entityType == null ? -1 : org.domi.furnace.server.item.SpawnEggColors.color(normalize(entityType), layer);
    }

    @Override
    public int itemUseDuration(org.domi.furnace.api.item.ItemStack stack) {
        if (stack == null || stack.isEmpty()) return 0;
        return org.domi.furnace.server.entity.MobItemUse.duration(ApiConvert.item(stack));
    }

    @Override
    public org.domi.furnace.api.text.Text itemHoverName(org.domi.furnace.api.item.ItemStack stack) {
        return org.domi.furnace.server.item.ItemNames.hoverName(stack == null ? org.domi.furnace.server.entity.ItemStack.EMPTY : ApiConvert.item(stack));
    }

    @Override
    public org.domi.furnace.api.text.Text itemDisplayName(org.domi.furnace.api.item.ItemStack stack) {
        return org.domi.furnace.server.item.ItemNames.displayName(stack == null ? org.domi.furnace.server.entity.ItemStack.EMPTY : ApiConvert.item(stack));
    }

    @Override
    public String blockEntityType(String block) {
        var blocks = org.domi.furnace.server.block.Blocks.get();
        int b = blocks.block(normalize(block));
        if (b < 0) return null;
        return blockEntityTypes()[b];
    }

    /** 블록 번호 → 블록 엔티티 종류(없으면 null). 바닐라 BlockEntityType.getValidBlocks 를 거꾸로 본 표. */
    private static volatile String[] BE_TYPES;

    private static String[] blockEntityTypes() {
        String[] t = BE_TYPES;
        if (t != null) return t;
        var blocks = org.domi.furnace.server.block.Blocks.get();
        t = new String[blocks.blockCount()];
        var origin = new org.domi.furnace.server.block.Pos(0, 0, 0);
        for (int b = 0; b < t.length; b++) {
            var be = org.domi.furnace.server.block.BlockBehaviors.ofBlock(b).newBlockEntity(origin, blocks.defaultState(b));
            if (be != null) t[b] = be.type();
        }
        // 상자는 Furnace 에서 자기 틀(ChestBlockEntity)로 만들고, 움직이는 피스톤의 블록 엔티티는 피스톤이 밀 때만 생긴다(바닐라 newBlockEntity 도 null).
        for (int b = 0; b < t.length; b++) {
            String chestType = org.domi.furnace.server.world.ChestBlockEntity.typeFor(blocks.defaultState(b));
            if (chestType != null) t[b] = chestType;
        }
        t[blocks.block("minecraft:moving_piston")] = "minecraft:piston";
        // 시험 블록은 블록 엔티티를 아직 옮기지 않았다 — 표(바닐라 getValidBlocks)만 맞춘다
        t[blocks.block("minecraft:test_block")] = "minecraft:test_block";
        t[blocks.block("minecraft:test_instance_block")] = "minecraft:test_instance_block";
        return BE_TYPES = t;
    }

    @Override
    public Optional<String> source(String registry, String key) {
        DynamicRegistries d = DynamicRegistries.current();
        return Optional.ofNullable(d == null ? null : d.source(normalize(registry), normalize(key)));
    }

    @Override
    public void disableEnchantment(FurnacePlugin owner, String key) {
        java.util.Objects.requireNonNull(owner, "owner");
        String k = normalize(key);
        if (!contains(ENCHANTMENT, k)) throw new IllegalArgumentException("unknown enchantment: " + key);
        EnchantmentToggles.disable(owner.name(), k);
    }

    @Override
    public boolean enableEnchantment(FurnacePlugin owner, String key) {
        java.util.Objects.requireNonNull(owner, "owner");
        return EnchantmentToggles.enable(owner.name(), normalize(key));
    }

    @Override
    public boolean isEnchantmentDisabled(String key) { return EnchantmentToggles.isDisabled(normalize(key)); }

    @Override
    public Set<String> disabledEnchantments() { return EnchantmentToggles.disabled(); }

    private static String normalize(String id) { return id.indexOf(':') < 0 ? "minecraft:" + id : id; }
}
