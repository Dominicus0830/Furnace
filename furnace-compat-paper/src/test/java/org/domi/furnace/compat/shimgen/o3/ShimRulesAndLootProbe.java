package org.domi.furnace.compat.shimgen.o3;

import com.google.gson.JsonParser;
import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DynamicOps;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.PackType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.nms.NmsLocalContainer;
import org.domi.furnace.test.FurnaceTestServer;

/** 전체 껍데기 쪽 — {@link RulesAndLootShellTest} 가 전체 껍데기 로더에 올려 부른다. Paper 몸통만 있는 멤버는 반사로 부른다. */
public final class ShimRulesAndLootProbe {

    /** 바닐라 기능만 켠 월드의 규칙(마인카트 최고 속도는 마인카트 개선이 켜져야 있다). */
    private static final net.minecraft.world.flag.FeatureFlagSet LOOSE = net.minecraft.world.flag.FeatureFlags.VANILLA_SET;
    private ShimRulesAndLootProbe() {}

    static void check(List<String> out, String what, Object expected, Object actual) { ShimBlockComponentsProbe.check(out, what, expected, actual); }

    static Object call(Object self, String name, Object... args) throws Exception { return ShimBlockComponentsProbe.call(self, name, args); }

    public static List<String> run() throws Exception {
        FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        List<String> out = new ArrayList<>();
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            server.loadChunk(0, 0);
            ServerLevel level = ((CraftWorld) Bukkit.getWorlds().get(0)).getHandle();
            ShimBlockEntityStateProbe.part(out, "rules", () -> rules(out, level));
            ShimBlockEntityStateProbe.part(out, "plugin rule", () -> pluginRule(out));
            ShimBlockEntityStateProbe.part(out, "suggestions", () -> suggestions(out));
            ShimBlockEntityStateProbe.part(out, "folder pack", () -> folderPack(out));
            ShimBlockEntityStateProbe.part(out, "plugin loot", () -> pluginLoot(out, level));
            ShimBlockEntityStateProbe.part(out, "server loot contents", () -> serverLoot(out));
        } finally {
            server.close();
        }
        return out;
    }

    /** 컴파일 머리에 없는 상수라 반사로 읽는다. */
    @SuppressWarnings("unchecked")
    static DynamicOps<Object> ops(String type) throws Exception { return (DynamicOps<Object>) Class.forName(type).getField("INSTANCE").get(null); }

    /** 월드 묶음은 월드를 보고, 복사본은 떨어져 나오고, 저장·읽기·옮기기는 Paper 몸통이 같은 표로 돈다. */
    static void rules(List<String> out, ServerLevel level) throws Exception {
        GameRules live = level.getGameRules();
        check(out, "one rule set per level", true, live == level.getGameRules());
        live.getRule(GameRules.RULE_KEEPINVENTORY).set(true, level);
        GameRules copy = (GameRules) call(live, "copy", LOOSE);
        live.getRule(GameRules.RULE_KEEPINVENTORY).set(false, level);
        check(out, "world rule", false, level.getWorld().getGameRuleValue(org.bukkit.GameRule.KEEP_INVENTORY));
        // 1.21.2 부터 copy 는 값 객체를 나눠 쓴다(바닐라가 값을 복사하지 않는다)
        check(out, "copy shares the values", false, copy.getBoolean(GameRules.RULE_KEEPINVENTORY));
        copy.getRule(GameRules.RULE_RANDOMTICKING).set(7, null);
        check(out, "copy shares the values both ways", 7, live.getInt(GameRules.RULE_RANDOMTICKING));

        CompoundTag tag = (CompoundTag) call(copy, "createTag");
        check(out, "saved rules", 52, tag.getAllKeys().size());
        check(out, "saved value", "7", tag.getString("randomTickSpeed"));
        Object saved = Class.forName("com.mojang.serialization.Dynamic").getConstructor(DynamicOps.class, Object.class).newInstance(ops("net.minecraft.nbt.NbtOps"), tag);
        GameRules read = GameRules.class.getConstructor(net.minecraft.world.flag.FeatureFlagSet.class, Class.forName("com.mojang.serialization.DynamicLike")).newInstance(LOOSE, saved);
        check(out, "read back", "7 false", read.getInt(GameRules.RULE_RANDOMTICKING) + " " + read.getBoolean(GameRules.RULE_KEEPINVENTORY));

        call(live, "assignFrom", copy, level);
        check(out, "assigned to the world", 7, level.getWorld().getGameRuleValue(org.bukkit.GameRule.RANDOM_TICK_SPEED));
        call(live, "assignFrom", new GameRules(LOOSE), level);
        check(out, "defaults assigned to the world", 3, level.getWorld().getGameRuleValue(org.bukkit.GameRule.RANDOM_TICK_SPEED));
        check(out, "bad number", false, live.getRule(GameRules.RULE_SPAWN_CHUNK_RADIUS).tryDeserialize("99"));
        check(out, "bad number leaves the value", 2, live.getInt(GameRules.RULE_SPAWN_CHUNK_RADIUS));

        List<String> seen = new ArrayList<>();
        call(live, "visitGameRuleTypes", new GameRules.GameRuleTypeVisitor() {
            @Override public void visitBoolean(GameRules.Key<GameRules.BooleanValue> key, GameRules.Type<GameRules.BooleanValue> type) { seen.add("b " + key.getId()); }
            @Override public void visitInteger(GameRules.Key<GameRules.IntegerValue> key, GameRules.Type<GameRules.IntegerValue> type) { seen.add("i " + key.getId()); }
        });
        check(out, "visited rules", 52, seen.size());
        check(out, "first visited (by name)", "b announceAdvancements", seen.get(0));
        check(out, "server defaults", true, sameDefaults());
    }

    /** 표에 적은 기본값이 서버 기본값과 같다. */
    static boolean sameDefaults() throws Exception {
        GameRules fresh = new GameRules(LOOSE);
        for (var rule : org.bukkit.GameRule.values()) {
            if (rule == org.bukkit.GameRule.MINECART_MAX_SPEED) continue;   // 실험 기능(minecart_improvements)을 켠 서버에만 있는 규칙
            for (var f : GameRules.class.getFields()) {
                if (f.getType() != GameRules.Key.class || !((GameRules.Key<?>) f.get(null)).getId().equals(rule.getName())) continue;
                @SuppressWarnings({"unchecked", "rawtypes"})
                GameRules.Value<?> value = fresh.getRule((GameRules.Key) f.get(null));
                if (!value.serialize().equals(String.valueOf(Bukkit.getWorlds().get(0).getGameRuleDefault(rule)))) return false;
            }
        }
        return true;
    }

    /** 플러그인이 반사로 규칙을 더하면 그 뒤의 묶음이 갖고, 같은 이름을 또 더하면 바닐라처럼 던진다. */
    static void pluginRule(List<String> out) throws Exception {
        Object type = call(GameRules.BooleanValue.class, "create", true);
        @SuppressWarnings("unchecked")
        GameRules.Key<GameRules.BooleanValue> key = (GameRules.Key<GameRules.BooleanValue>) call(GameRules.class, "register", "probeRule", GameRules.Category.MISC, type);
        try {
            check(out, "plugin rule default", true, new GameRules(LOOSE).getBoolean(key));
            check(out, "category", "gamerule.category.misc", key.getCategory().getDescriptionId());
            try {
                call(GameRules.class, "register", "probeRule", GameRules.Category.MISC, type);
                out.add("the second registration did not throw");
            } catch (IllegalStateException e) {
                check(out, "duplicate", "Duplicate game rule registration for probeRule", e.getMessage());
            }
        } finally {
            var types = GameRules.class.getDeclaredField("GAME_RULE_TYPES");
            types.setAccessible(true);
            ((java.util.Map<?, ?>) types.get(null)).remove(key);
        }
    }

    @SuppressWarnings("unchecked")
    static List<String> suggest(String input, boolean tags) throws Exception {
        var found = ((CompletableFuture<Suggestions>) call(BlockStateParser.class, "fillSuggestions", BuiltInRegistries.BLOCK, new SuggestionsBuilder(input, 0), tags, true)).get();
        return found.getList().stream().map(Suggestion::getText).toList();
    }

    static void suggestions(List<String> out) throws Exception {
        check(out, "block ids", true, suggest("oak_lo", false).contains("minecraft:oak_log"));
        check(out, "property names", List.of("axis="), suggest("oak_log[", false).stream().filter(s -> !s.equals("]")).toList());
        check(out, "property values", List.of("x", "y", "z"), suggest("oak_log[axis=", false));
        check(out, "after a value", List.of("]"), suggest("oak_log[axis=y", false).stream().filter(s -> s.equals("]")).toList());
        check(out, "block entity data", List.of("{"), suggest("chest[facing=north]", false));
    }

    static void folderPack(List<String> out) throws Exception {
        Path dir = Files.createTempDirectory("probe-pack");
        Files.createDirectories(dir.resolve("data/probe/loot_table"));
        Files.writeString(dir.resolve("data/probe/loot_table/one.json"), "{}");
        Files.writeString(dir.resolve("pack.mcmeta"), "{\"pack\":{\"pack_format\":48,\"description\":\"probe\"}}");
        var location = new net.minecraft.server.packs.PackLocationInfo("probe", net.minecraft.network.chat.Component.literal("probe"),
                net.minecraft.server.packs.repository.PackSource.DEFAULT, java.util.Optional.empty());
        var supplier = (net.minecraft.server.packs.repository.Pack.ResourcesSupplier) Class.forName("net.minecraft.server.packs.PathPackResources$PathResourcesSupplier")
                .getConstructor(Path.class).newInstance(dir);
        try (var pack = supplier.openPrimary(location)) {
            check(out, "pack id", "probe", pack.packId());
            check(out, "namespaces", java.util.Set.of("probe"), call(pack, "getNamespaces", PackType.SERVER_DATA));
            check(out, "root file", true, call(pack, "getRootResource", (Object) new String[] {"pack.mcmeta"}) != null);
            check(out, "missing root file", null, call(pack, "getRootResource", (Object) new String[] {"nope"}));
        }
    }

    static final String TABLE = """
            {"type":"minecraft:chest","pools":[{"rolls":{"type":"minecraft:uniform","min":4,"max":9},"entries":[
              {"type":"minecraft:item","name":"minecraft:diamond","weight":3,"functions":[{"function":"minecraft:set_count","count":{"type":"minecraft:uniform","min":2,"max":40}}]},
              {"type":"minecraft:item","name":"minecraft:stick","weight":2},
              {"type":"minecraft:empty"}]}]}""";

    /** 코덱으로 읽은 표를 Paper 몸통이 굴린다 — 같은 JSON 을 서버 전리품 엔진(바닐라 정답기로 확인된 것)이 굴린 것과 시드마다 같다. */
    @SuppressWarnings("unchecked")
    static void pluginLoot(List<String> out, ServerLevel level) throws Exception {
        Codec<LootTable> codec = (Codec<LootTable>) LootTable.class.getField("DIRECT_CODEC").get(null);
        LootTable table = codec.parse(ops("com.mojang.serialization.JsonOps"), JsonParser.parseString(TABLE)).getOrThrow();
        check(out, "parameter set by name", true, table.getParamSet() == LootContextParamSets.CHEST);
        LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, new Vec3(8, 80, 8)).create(LootContextParamSets.CHEST);
        for (long seed = 1; seed <= 20; seed++) {
            List<String> rolled = new ArrayList<>();
            for (ItemStack s : table.getRandomItems(params, seed)) rolled.add(text(s));
            check(out, "roll " + seed, ServerLootRolls.roll(TABLE, seed), rolled);
            NmsLocalContainer chest = new NmsLocalContainer(27, null);
            table.fill(chest, params, seed);
            List<String> cells = new ArrayList<>();
            for (int i = 0; i < 27; i++) cells.add(chest.getItem(i).isEmpty() ? "-" : text(chest.getItem(i)));
            check(out, "fill " + seed, ServerLootRolls.fill(TABLE, seed), cells);
        }
        check(out, "written back", true, codec.encodeStart(ops("com.mojang.serialization.JsonOps"), table).getOrThrow().toString().startsWith("{\"type\":\"minecraft:chest\""));
    }

    static String text(ItemStack s) { return s.getCount() + " " + BuiltInRegistries.ITEM.getKey(s.getItem()); }

    /** 서버 데이터 팩 표의 손잡이는 내용을 읽으려 하면 조용히 빈 표가 되지 않고 던진다. */
    @SuppressWarnings("unchecked")
    static void serverLoot(List<String> out) throws Exception {
        Codec<LootTable> codec = (Codec<LootTable>) LootTable.class.getField("DIRECT_CODEC").get(null);
        try {
            codec.encodeStart(ops("com.mojang.serialization.JsonOps"), LootTable.furnaceOf("minecraft:chests/simple_dungeon", LootContextParamSets.CHEST));
            out.add("encoding a server table did not throw");
        } catch (org.domi.furnace.compat.nms.UnsupportedNmsCall expected) {
            // 기대한 길
        }
    }
}
