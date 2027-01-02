package furnacetools;

import com.google.gson.Gson;
import com.mojang.datafixers.util.Pair;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.RegistryDataLoader;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterList;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

/**
 * 도구가 없던 표들. 인자: 출력 경로 15개 —
 * blocks blockstates fire items spawn_egg_colors entity_meta painting_variants entity_types particle_types biome_parameters biome_parameters_nether biome_parameters_winter_drop
 * biome_temperatures biome_spawners registries client-registries.
 */
public class ExportTables {
    public static void main(String[] a) throws Exception {
        Vanilla.boot();
        HolderLookup.Provider data = Vanilla.lookup();
        int i = 0;
        blocks(a[i++], a[i++]);
        fire(a[i++]);
        items(data, a[i++], a[i++]);
        entityMeta(a[i++]);
        paintings(data, a[i++]);
        try (PrintStream out = open(a[i++])) {
            for (EntityType<?> t : BuiltInRegistries.ENTITY_TYPE) out.print(BuiltInRegistries.ENTITY_TYPE.getKey(t) + "\n");
        }
        try (PrintStream out = open(a[i++])) {
            for (var t : BuiltInRegistries.PARTICLE_TYPE) out.print(BuiltInRegistries.PARTICLE_TYPE.getKey(t) + "\n");
        }
        biomes(data, a[i++], a[i++], a[i++], a[i++], a[i++]);
        registries(data, a[i++], a[i]);
    }

    static PrintStream open(String path) throws IOException {
        return new PrintStream(new FileOutputStream(path), false, "UTF-8");
    }

    static void blocks(String maxIds, String states) throws IOException {
        Map<String, Integer> max = new TreeMap<>();
        int total = Block.BLOCK_STATE_REGISTRY.size();
        try (PrintStream out = open(states)) {
            out.print("# states " + total + "\n");
            for (Block block : BuiltInRegistries.BLOCK) {
                String name = BuiltInRegistries.BLOCK.getKey(block).toString();
                max.put(name, Block.getId(block.defaultBlockState()));
                for (BlockState st : block.getStateDefinition().getPossibleStates()) {
                    int id = Block.getId(st);
                    StringBuilder line = new StringBuilder(name);
                    char sep = ';';
                    for (var e : new TreeMap<>(properties(st)).entrySet()) {
                        line.append(sep).append(e.getKey()).append('=').append(e.getValue());
                        sep = ',';
                    }
                    out.print(line.append(' ').append(id).append('\n'));
                }
            }
        }
        try (PrintStream out = open(maxIds)) {
            out.print("# states " + total + "\n");
            max.forEach((k, v) -> out.print(k + " " + v + "\n"));
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    static Map<String, String> properties(BlockState st) {
        Map<String, String> m = new java.util.LinkedHashMap<>();
        for (Property p : st.getProperties()) m.put(p.getName(), p.getName((Comparable) st.getValue(p)));
        return m;
    }

    /** FireBlock 의 불붙음·타 없어짐 표(비공개 필드). 블록 등록 순. */
    static void fire(String path) throws Exception {
        FireBlock.bootStrap();
        List<Map<Block, Integer>> maps = new ArrayList<>();
        for (Field f : FireBlock.class.getDeclaredFields()) {
            f.setAccessible(true);
            if (!java.lang.reflect.Modifier.isStatic(f.getModifiers()) && it.unimi.dsi.fastutil.objects.Object2IntMap.class.isAssignableFrom(f.getType()))
                maps.add((Map<Block, Integer>) f.get(Blocks.FIRE));
        }
        // 선언 순서: igniteOdds, burnOdds
        try (PrintStream out = open(path)) {
            out.print("# 바닐라 FireBlock.bootStrap 의 setFlammable(블록, 불붙음 확률, 타 없어짐 확률). 블록 이름 ignite burn\n");
            for (Block b : BuiltInRegistries.BLOCK)
                if (maps.get(0).containsKey(b))
                    out.print(BuiltInRegistries.BLOCK.getKey(b).getPath() + " " + maps.get(0).get(b) + " " + maps.get(1).get(b) + "\n");
        }
    }

    static void items(HolderLookup.Provider data, String ids, String eggs) throws IOException {
        Map<String, Integer> byName = new TreeMap<>();
        for (Item item : BuiltInRegistries.ITEM) byName.put(BuiltInRegistries.ITEM.getKey(item).toString(), BuiltInRegistries.ITEM.getId(item));
        try (PrintStream out = open(ids)) {
            byName.forEach((k, v) -> out.print(k + " " + v + "\n"));
        }
        try (PrintStream out = open(eggs)) {
            // 1.21.4 부터 알 색은 클라이언트 아이템 모델에만 있고 서버 jar 에는 없다
            if (!Vanilla.has(SpawnEggItem.class, "getColor", 1)) {
                out.print("# 바닐라 " + Vanilla.mc() + " 서버 jar 에는 스폰 알 색이 없다(클라이언트 아이템 모델이 가진다).\n");
                return;
            }
            out.print("# 스폰 알 색(바닐라 " + Vanilla.mc() + " Items 의 SpawnEggItem 생성자 인자, Paper 서버 jar 바이트코드에서 추출): 엔티티종류 배경색 점색(0xRRGGBB)\n");
            for (Item item : BuiltInRegistries.ITEM)
                if (item instanceof SpawnEggItem egg)
                    out.print(BuiltInRegistries.ENTITY_TYPE.getKey((EntityType<?>) Vanilla.call(egg, "getType", new net.minecraft.world.item.ItemStack(egg))) + " "
                            + ((int) Vanilla.call(egg, "getColor", 0) & 0xFFFFFF) + " " + ((int) Vanilla.call(egg, "getColor", 1) & 0xFFFFFF) + "\n");
        }
    }

    /** 종류 분류 canSummon canSpawnFarFromPlayer fireImmune. 레지스트리 순. */
    static void entityMeta(String path) throws IOException {
        try (PrintStream out = open(path)) {
            for (EntityType<?> t : BuiltInRegistries.ENTITY_TYPE)
                out.print(BuiltInRegistries.ENTITY_TYPE.getKey(t).getPath() + " " + t.getCategory().getName() + " " + bit(t.canSummon()) + " "
                        + bit(t.canSpawnFarFromPlayer()) + " " + bit(t.fireImmune()) + "\n");
        }
    }

    static int bit(boolean b) {
        return b ? 1 : 0;
    }

    static void paintings(HolderLookup.Provider data, String path) throws IOException {
        Map<String, String> rows = new TreeMap<>();
        var ops = data.createSerializationContext(com.mojang.serialization.JsonOps.INSTANCE);
        data.lookupOrThrow(Registries.PAINTING_VARIANT).listElements().forEach(h -> {
            // 제목·작가는 1.21.2 부터 있다. 필드를 바로 부르면 옛 판에서 컴파일되지 않으므로 코덱 출력에서 읽는다
            var o = net.minecraft.world.entity.decoration.PaintingVariant.DIRECT_CODEC.encodeStart(ops, h.value()).getOrThrow().getAsJsonObject();
            String text = o.has("title") || o.has("author") ? " " + paintingText(o, "title") + " " + paintingText(o, "author") : "";
            rows.put(Vanilla.path(h.key()), h.value().width() + " " + h.value().height() + text);
        });
        try (PrintStream out = open(path)) {
            rows.forEach((k, v) -> out.print(k + " " + v + "\n"));
        }
    }

    /** 색 하나 + 번역 키 하나인 글을 "색:키" 로, 없으면 "-". 다른 모양이면 표로 옮길 수 없으므로 멈춘다. */
    private static String paintingText(com.google.gson.JsonObject o, String key) {
        if (!o.has(key)) return "-";
        var t = o.getAsJsonObject(key);
        if (t.size() != 2 || !t.has("color") || !t.has("translate")) throw new IllegalStateException("painting " + key + " has a new shape: " + t);
        return t.get("color").getAsString() + ":" + t.get("translate").getAsString();
    }

    static void biomes(HolderLookup.Provider data, String overworld, String nether, String winterDrop, String temperatures, String spawners) throws IOException {
        var presets = MultiNoiseBiomeSourceParameterList.knownPresets();
        TreeSet<String> overworldBiomes = new TreeSet<>();
        boolean hasWinterDrop = false;
        for (var e : presets.entrySet()) {
            // 1.21.3 에는 실험 기능용 overworld_winter_drop 프리셋도 있다(그 팩을 켠 월드만 쓴다)
            String preset = (String) Vanilla.call(Vanilla.call(e.getKey(), "id"), "getPath");
            String path = preset.equals("overworld") ? overworld : preset.equals("nether") ? nether : preset.equals("overworld_winter_drop") ? winterDrop : null;
            if (path == null) continue;
            hasWinterDrop |= path.equals(winterDrop);
            List<Pair<Climate.ParameterPoint, ResourceKey<Biome>>> list = e.getValue().values();
            try (PrintStream out = open(path)) {
                out.print("[\n");
                for (int n = 0; n < list.size(); n++) {
                    Climate.ParameterPoint p = list.get(n).getFirst();
                    String biome = Vanilla.location(list.get(n).getSecond()).toString();
                    if (preset.equals("overworld")) overworldBiomes.add(biome);
                    out.print("  {\"biome\":\"" + biome + "\",\"temperature\":" + range(p.temperature()) + ",\"humidity\":" + range(p.humidity())
                            + ",\"continentalness\":" + range(p.continentalness()) + ",\"erosion\":" + range(p.erosion()) + ",\"depth\":" + range(p.depth())
                            + ",\"weirdness\":" + range(p.weirdness()) + ",\"offset\":" + p.offset() + "}" + (n + 1 < list.size() ? "," : "") + "\n");
                }
                out.print("]\n");
            }
        }
        // 그 프리셋이 없는 판은 빈 목록
        if (!hasWinterDrop) try (PrintStream out = open(winterDrop)) { out.print("[]\n"); }
        HolderLookup.RegistryLookup<Biome> biomes = data.lookupOrThrow(Registries.BIOME);
        Map<String, Biome> all = new TreeMap<>();
        biomes.listElements().forEach(h -> all.put(Vanilla.location(h.key()).toString(), h.value()));
        try (PrintStream out = open(temperatures)) {
            out.print("{\n");
            int n = 0;
            for (String name : overworldBiomes)
                out.print("  \"" + name + "\": " + all.get(name).getBaseTemperature() + (++n < overworldBiomes.size() ? "," : "") + "\n");
            out.print("}\n");
        }
        Map<String, Object> json = new TreeMap<>();
        all.forEach((name, biome) -> {
            MobSpawnSettings s = (MobSpawnSettings) spawnValue(biome, "getMobSettings", "NATURAL_MOB_SPAWNS", biome);
            Map<String, Object> costs = new TreeMap<>();
            for (EntityType<?> t : BuiltInRegistries.ENTITY_TYPE) {
                MobSpawnSettings.MobSpawnCost c = s.getMobSpawnCost(t);
                if (c != null) costs.put(BuiltInRegistries.ENTITY_TYPE.getKey(t).toString(), new TreeMap<>(Map.of("charge", c.charge(), "energy_budget", c.energyBudget())));
            }
            Map<String, Object> lists = new TreeMap<>();
            for (MobCategory cat : MobCategory.values()) {
                List<Object> entries = new ArrayList<>();
                for (Object d : (List<?>) Vanilla.call(Vanilla.call(s, Vanilla.has(MobSpawnSettings.class, "getMobs", 1) ? "getMobs" : "getMobsToSpawn", cat), "unwrap")) entries.add(spawner(d));
                lists.put(cat.getName(), entries);
            }
            json.put(name, new TreeMap<>(Map.of("costs", costs, "prob", spawnValue(s, "getCreatureProbability", "CREATURE_WORLD_GEN_SPAWN_PROBABILITY", biome), "spawners", lists)));
        });
        try (PrintStream out = open(spawners)) {
            out.print(new Gson().toJson(json));
        }
    }

    /** 바이옴의 스폰 값. 26.3 부터 메서드가 아니라 바이옴의 환경 속성에 있다(적지 않은 바이옴은 그 속성의 기본값). */
    static Object spawnValue(Object target, String getter, String attribute, Biome biome) {
        if (Vanilla.has(target.getClass(), getter, 0)) return Vanilla.call(target, getter);
        try {
            Object a = Class.forName("net.minecraft.world.attribute.EnvironmentAttributes").getField(attribute).get(null);
            return Vanilla.call(Vanilla.call(biome, "getAttributes"), "applyModifier", a, Vanilla.call(a, "defaultValue"));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** 스폰 목록 한 줄. 26.3 부터 마릿수가 최소·최대 두 수가 아니라 수 공급원(IntProvider)이다. 1.21.5 부터 무게가 SpawnerData 밖(Weighted)에 있고 SpawnerData 는 record 다. */
    static Map<String, Object> spawner(Object d) {
        Object type, weight, min, max;
        if (d instanceof MobSpawnSettings.SpawnerData) {
            type = field(d, "type");
            min = field(d, "minCount");
            max = field(d, "maxCount");
            weight = Vanilla.call(Vanilla.call(d, "getWeight"), "asInt");
        } else {
            Object data = Vanilla.call(d, "value");
            type = Vanilla.call(data, "type");
            boolean pair = Vanilla.has(data.getClass(), "minCount", 0);
            Object count = pair ? null : Vanilla.call(data, "count");
            min = pair ? Vanilla.call(data, "minCount") : bound(count, "min");
            max = pair ? Vanilla.call(data, "maxCount") : bound(count, "max");
            weight = Vanilla.call(d, "weight");
        }
        return new TreeMap<>(Map.of("type", BuiltInRegistries.ENTITY_TYPE.getKey((EntityType<?>) type).toString(),
                "weight", weight, "minCount", min, "maxCount", max));
    }

    /** IntProvider 의 끝 값. 고르게 뽑는 것과 정해진 수만 최소·최대로 줄일 수 있다(다른 분포가 나오면 표 모양을 바꿔야 한다). */
    static Object bound(Object provider, String end) {
        String kind = provider.getClass().getSimpleName();
        if (!kind.equals("UniformInt") && !kind.equals("ConstantInt")) throw new IllegalStateException("스폰 마릿수 분포를 최소·최대로 적을 수 없다: " + provider);
        return Vanilla.call(provider, end + "Inclusive");
    }

    static Object field(Object o, String name) {
        try {
            return o.getClass().getField(name).get(o);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** 접속 때 보내는 동기화 레지스트리의 항목, 그리고 클라이언트가 아는 레지스트리 이름 전부. */
    static void registries(HolderLookup.Provider data, String synced, String client) throws IOException {
        TreeSet<String> names = new TreeSet<>();
        for (var r : BuiltInRegistries.REGISTRY) names.add(Vanilla.location(r.key()).toString());
        TreeSet<String> remote = new TreeSet<>();
        try (PrintStream out = open(synced)) {
            for (var reg : RegistryDataLoader.SYNCHRONIZED_REGISTRIES) {
                String name = Vanilla.location(reg.key()).toString();
                remote.add(name);
                TreeSet<String> elements = new TreeSet<>();
                data.lookupOrThrow(reg.key()).listElementIds().forEach(k -> elements.add(Vanilla.location(k).toString()));
                for (String e : elements) out.print(name + " " + e + "\n");
            }
        }
        try (PrintStream out = open(client)) {
            out.print("# 바닐라 " + Vanilla.mc() + " 클라이언트가 가진 레지스트리 이름(RegistryAccess 정적 층 + 원격 층). 명령 인자 registry_key·update_tags 쓰기 검사용.\n");
            out.print("# 정적 " + names.size() + "개: 바닐라 서버 jar 의 BuiltInRegistries.REGISTRY 를 돌려 뽑음. 동기화 " + remote.size() + "개: RegistrySynchronization.NETWORKABLE_REGISTRIES(= registries/" + Vanilla.mc() + ".txt 의 첫 열).\n");
            for (String n : names) out.print(n + "\n");
            for (String n : remote) out.print(n + "\n");
        }
    }

    static String range(Climate.Parameter p) {
        return "[" + p.min() + "," + p.max() + "]";
    }
}
