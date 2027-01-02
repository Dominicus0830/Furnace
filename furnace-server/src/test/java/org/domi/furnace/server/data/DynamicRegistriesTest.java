// D2: 데이터 주도 동기화 레지스트리 — 바닐라 데이터만이면 내장 목록과 순서까지 같고(데이터 없이 보냄), 월드 데이터 팩이 더하거나
// 덮어쓴 항목은 데이터째 보낸다. JSON→NBT 는 바닐라 JsonOps.convertTo(NbtOps) 규칙. 마법부여 끄기는 선택에서만 뺀다.
package org.domi.furnace.server.data;

import org.domi.furnace.api.GameVersion;
import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.domi.furnace.server.loot.LootStack;
import org.domi.furnace.server.loot.EnchantmentToggles;
import org.domi.furnace.server.loot.Enchantments;
import org.domi.furnace.server.loot.LootRegistries;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.net.io.nbt.NbtList;
import org.domi.furnace.server.net.protocol.configuration.RegistryData;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.world.Difficulty;
import org.domi.furnace.server.world.GameMode;
import org.domi.furnace.server.world.gen.noise.XoroshiroRandomSource;
import org.domi.furnace.server.world.storage.LevelData;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DynamicRegistriesTest {

    private static final Path VANILLA = Path.of("../tools/vanilla-data/server-" + GameVersion.MINECRAFT);
    private static final RegistrySet BUILTIN = RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt");

    @TempDir Path tmp;

    @AfterEach
    void reset() { EnchantmentToggles.reset(); }

    private static void write(Path p, String s) throws IOException {
        Files.createDirectories(p.getParent());
        Files.writeString(p, s, StandardCharsets.UTF_8);
    }

    private static void assumeVanilla() {
        Assumptions.assumeTrue(Files.isDirectory(VANILLA.resolve("data/minecraft/enchantment")), "로컬 바닐라 데이터 없음");
    }

    @Test
    void jsonToNbtFollowsNbtOpsRules() {
        NbtCompound c = JsonNbt.compound(JsonParser.parseString("""
                {"s":"x","b":true,"i":5,"big":70000,"l":5000000000,"f":0.5,"d":0.1,"n":null,
                 "bytes":[1,2],"ints":[100000,200000],"shorts":[1000,2000],"mixed":[1,1000],"strs":["a","b"],"objs":[{"a":1},"t"],"empty":[]}""").getAsJsonObject());
        assertEquals("x", c.getString("s"));
        assertEquals((byte) 1, c.tags().get("b"));
        assertEquals((byte) 5, c.tags().get("i"));
        assertEquals(70000, c.tags().get("big"));
        assertEquals(5000000000L, c.tags().get("l"));
        assertEquals(0.5F, c.tags().get("f"));
        assertEquals(0.1, c.tags().get("d"));
        assertFalse(c.contains("n"), "null 은 빠진다");
        // 1.21.5+ NbtOps 는 수 목록을 배열 태그로 바꾸지 않는다
        assertEquals(NbtIo.TAG_BYTE, ((NbtList) c.tags().get("bytes")).elementType());
        assertEquals(NbtIo.TAG_INT, ((NbtList) c.tags().get("ints")).elementType());
        assertEquals(NbtIo.TAG_SHORT, ((NbtList) c.tags().get("shorts")).elementType(), "short 는 배열 태그가 없어 리스트");
        NbtList mixed = (NbtList) c.tags().get("mixed");
        assertEquals(NbtIo.TAG_COMPOUND, mixed.elementType(), "섞인 리스트는 {\"\": 값} 으로 싼다");
        assertEquals((byte) 1, ((NbtCompound) mixed.get(0)).tags().get(""));
        assertEquals(NbtIo.TAG_STRING, ((NbtList) c.tags().get("strs")).elementType());
        NbtList objs = (NbtList) c.tags().get("objs");
        assertEquals(1, ((NbtCompound) objs.get(0)).tags().get("a") instanceof Byte b ? b.intValue() : -1, "compound 는 그대로");
        assertEquals("t", ((NbtCompound) objs.get(1)).getString(""));
        assertEquals(0, ((NbtList) c.tags().get("empty")).size());
    }

    @Test
    void registryDataPacketCarriesDataOnlyForUnknownEntries() throws Exception {
        NbtCompound d = new NbtCompound();
        d.putString("asset_id", "x:y");
        RegistrySet set = BUILTIN.with("minecraft:painting_variant", List.of("minecraft:alban", "x:y"), java.util.Map.of("x:y", d));
        ByteBuf buf = Unpooled.buffer();
        new RegistryData("minecraft:painting_variant", set.entries("minecraft:painting_variant"),
                set).write(buf);
        assertEquals("minecraft:painting_variant", Types.readString(buf, 32767));
        assertEquals(2, Types.readVarInt(buf));
        assertEquals("minecraft:alban", Types.readString(buf, 32767));
        assertFalse(buf.readBoolean());
        assertEquals("x:y", Types.readString(buf, 32767));
        assertTrue(buf.readBoolean());
        byte[] rest = new byte[buf.readableBytes()];
        buf.readBytes(rest);
        assertEquals("x:y", ((NbtCompound) NbtIo.readUnnamed(rest)).getString("asset_id"));
    }

    /**
     * minecraft:core 를 모르는 클라에게 보내는 바닐라 항목의 NBT(숫자 종류까지) — 바닐라 1.21.8 의 동기화 코덱(NbtOps)이 쓰는 것을 {@link #canonical} 로 적은 값의
     * SHA-256 앞 16자리(2027-01-02, 바닐라 1.21.8 서버에 봇으로 접속해 받은 내용과 같음). 채팅 유형은 바닐라 7개만.
     */
    private static final java.util.Map<String, String> PAPER_FULL_DATA = java.util.Map.ofEntries(
            java.util.Map.entry("minecraft:banner_pattern", "ba9dd5627674504e"),
            java.util.Map.entry("minecraft:cat_variant", "6839d31fc84bf821"),
            java.util.Map.entry("minecraft:chat_type", "f45775429ac2d664"),
            java.util.Map.entry("minecraft:chicken_variant", "f47fbd44f1bbc619"),
            java.util.Map.entry("minecraft:cow_variant", "19bf34f289dc4cbb"),
            java.util.Map.entry("minecraft:damage_type", "9516b465476f76f6"),
            java.util.Map.entry("minecraft:dialog", "b52a9464aff1ba1d"),
            java.util.Map.entry("minecraft:dimension_type", "8eadac8d169af560"),
            java.util.Map.entry("minecraft:enchantment", "71c4353fe8e63923"),
            java.util.Map.entry("minecraft:frog_variant", "f97931f611d40acf"),
            java.util.Map.entry("minecraft:instrument", "6cd9748facbed998"),
            java.util.Map.entry("minecraft:jukebox_song", "c018dbbdfd8c2951"),
            java.util.Map.entry("minecraft:painting_variant", "a0a334bf0f8b2ea6"),
            java.util.Map.entry("minecraft:pig_variant", "41c0213f7c296cc5"),
            java.util.Map.entry("minecraft:test_environment", "9cac0cca6f4156d8"),
            java.util.Map.entry("minecraft:test_instance", "0971bc6b2ab1527f"),
            java.util.Map.entry("minecraft:trim_material", "22038116cc928c78"),
            java.util.Map.entry("minecraft:trim_pattern", "0efee0328eff81a1"),
            java.util.Map.entry("minecraft:wolf_sound_variant", "b96852c12b794172"),
            java.util.Map.entry("minecraft:wolf_variant", "f6d9a7bbead39d3d"),
            java.util.Map.entry("minecraft:worldgen/biome", "18a98e78ed6ff8db"));

    /** 키 순서를 없앤 글자 꼴: 숫자는 종류 글자 + 값(소수는 비트). */
    private static String canonical(Object v) {
        return switch (v) {
            case String s -> "s\"" + s + "\"";
            case NbtCompound c -> new java.util.TreeMap<>(c.tags()).entrySet().stream().map(e -> e.getKey() + "=" + canonical(e.getValue()))
                    .collect(java.util.stream.Collectors.joining(",", "{", "}"));
            case NbtList l -> java.util.stream.IntStream.range(0, l.size()).mapToObj(i -> canonical(l.get(i))).collect(java.util.stream.Collectors.joining(",", "[", "]"));
            case int[] a -> "i" + java.util.Arrays.toString(a).replace(" ", "");
            case byte[] a -> "b" + java.util.Arrays.toString(a).replace(" ", "");
            case long[] a -> "q" + java.util.Arrays.toString(a).replace(" ", "");
            case Byte b -> "b" + b;
            case Short s -> "s" + s;
            case Integer i -> "i" + i;
            case Long l -> "l" + l;
            case Float f -> String.format("f%08x", Float.floatToIntBits(f));
            case Double d -> String.format("d%016x", Double.doubleToLongBits(d));
            default -> throw new AssertionError(v.getClass());
        };
    }

    @Test
    void clientsWithoutTheCorePackGetTheSameFullDataAsPaper() throws Exception {
        assumeVanilla();
        PackRepository repo = new PackRepository(VANILLA, null);
        repo.reload();
        repo.setSelected(List.of("vanilla"));
        try (ResourceManager rm = repo.openResourceManager()) {
            RegistrySet set = DynamicRegistries.load(BUILTIN, rm, List.of()).registries();
            assertEquals(PAPER_FULL_DATA.keySet(), java.util.Set.copyOf(set.registryKeys()));
            var got = new java.util.TreeMap<String, String>();
            for (String r : set.registryKeys()) {
                StringBuilder all = new StringBuilder();
                for (String e : set.entries(r)) {
                    if (!e.startsWith("minecraft:")) continue;
                    NbtCompound full = set.fullData(r, e);
                    assertNotNull(full, r + " " + e);
                    assertNull(set.data(r, e), "core 를 아는 클라에게는 여전히 데이터 없이");
                    all.append(all.isEmpty() ? "" : "\n").append(e).append(' ').append(canonical(full));
                }
                byte[] sha = java.security.MessageDigest.getInstance("SHA-256").digest(all.toString().getBytes(StandardCharsets.UTF_8));
                got.put(r, java.util.HexFormat.of().formatHex(sha).substring(0, 16));
            }
            assertEquals(new java.util.TreeMap<>(PAPER_FULL_DATA), got);
        }
        assertNull(BUILTIN.fullData("minecraft:damage_type", "minecraft:arrow"), "바닐라 데이터가 없으면 데이터 없이");
    }

    @Test
    void vanillaDataReproducesBuiltinOrderWithoutData() {
        assumeVanilla();
        PackRepository repo = new PackRepository(VANILLA, null);
        repo.reload();
        repo.setSelected(List.of("vanilla"));
        try (ResourceManager rm = repo.openResourceManager()) {
            DynamicRegistries d = DynamicRegistries.load(BUILTIN, rm, List.of());
            for (String r : DynamicRegistries.DATA_DRIVEN) {
                if (r.equals("minecraft:chat_type")) continue;
                assertEquals(BUILTIN.entries(r), d.registries().entries(r), r + " 순서");
                assertFalse(d.registries().hasData(r), r + " 는 바닐라 그대로라 데이터 없이");
                assertEquals(BUILTIN.entries(r).size(), d.definitions(r).size(), r + " 정의");
            }
            // 채팅 유형: 바닐라 7개(데이터 없이) + Paper 내장 팩의 paper:raw(데이터 실음). 순서는 ResourceLocation 순(경로 먼저) —
            // "raw" 가 msg_command_outgoing 과 say_command 사이(Paper 1.21.1 과 같다)
            String ct = "minecraft:chat_type";
            List<String> expected = new java.util.ArrayList<>(BUILTIN.entries(ct));
            expected.add(expected.indexOf("minecraft:say_command"), "paper:raw");
            assertEquals(expected, d.registries().entries(ct));
            for (String e : BUILTIN.entries(ct)) assertEquals(null, d.registries().data(ct, e), e);
            NbtCompound raw = d.registries().data(ct, "paper:raw");
            assertEquals("%s", raw.getCompound("chat").getString("translation_key"));
            assertEquals("paper", d.source(ct, "paper:raw"));
            assertEquals(BUILTIN.registryKeys(), d.registries().registryKeys(), "레지스트리 순서도 그대로");
            assertEquals("vanilla", d.source("minecraft:enchantment", "minecraft:sharpness"));
        }
    }

    @Test
    void worldDatapackAddsAndOverridesEntries() throws Exception {
        assumeVanilla();
        Path world = tmp.resolve("world");
        Path pack = world.resolve("datapacks/extra");
        write(pack.resolve("pack.mcmeta"), "{\"pack\":{\"pack_format\":48,\"description\":\"x\"}}");
        write(pack.resolve("data/extra/wolf_variant/aaa.json"),
                "{\"assets\":{\"wild\":\"extra:w\",\"tame\":\"extra:t\",\"angry\":\"extra:a\"},\"spawn_conditions\":[{\"condition\":{\"type\":\"minecraft:biome\",\"biomes\":\"#minecraft:is_forest\"},\"priority\":1}]}");
        write(pack.resolve("data/extra/painting_variant/broken.json"), "{\"asset_id\":\"extra:broken\",\"width\":40,\"height\":1}");
        write(pack.resolve("data/minecraft/enchantment/sharpness.json"), Files.readString(VANILLA.resolve("data/minecraft/enchantment/sharpness.json"))
                .replace("\"max_level\": 5", "\"max_level\": 7"));
        write(pack.resolve("data/extra/instrument/kazoo.json"),
                "{\"sound_event\":\"minecraft:block.bell.use\",\"use_duration\":1.5,\"range\":32.0,\"description\":\"Kazoo\"}");
        write(pack.resolve("data/extra/instrument/silent.json"),
                "{\"sound_event\":\"minecraft:block.bell.use\",\"use_duration\":0,\"range\":32.0,\"description\":\"x\"}");
        LevelData level = LevelData.create("world", 1L, true, false, GameMode.SURVIVAL, false, Difficulty.EASY, List.of(), List.of());
        try (DataPackManager m = DataPackManager.start(VANILLA, world, level, BUILTIN, true, List.of("vanilla"), List.of())) {
            RegistrySet r = RegistrySet.current();
            var horn = new org.domi.furnace.server.entity.ItemStack(org.domi.furnace.server.item.ItemContext.id("minecraft:item", "goat_horn"), 1);
            var kazoo = org.domi.furnace.server.item.ItemTools.with(horn, "minecraft:instrument", "extra:kazoo");
            assertEquals(new org.domi.furnace.server.entity.ItemEffects.Instrument("minecraft:block.bell.use", 30, 32.0F),
                    org.domi.furnace.server.entity.ItemEffects.instrumentOf(kazoo), "데이터 팩 악기");
            assertEquals(new org.domi.furnace.server.entity.ItemEffects.Instrument("minecraft:item.goat_horn.sound.0", 140, 256.0F),
                    org.domi.furnace.server.entity.ItemEffects.instrumentOf(horn), "컴포넌트가 없으면 goat_horns 태그의 첫 악기");
            assertEquals(32.0F, r.data("minecraft:instrument", "extra:kazoo").tags().get("range"));
            assertFalse(r.entries("minecraft:instrument").contains("extra:silent"), "사용 시간은 양수");
            List<String> wolves = r.entries("minecraft:wolf_variant");
            assertEquals("extra:aaa", wolves.get(0), "경로 'aaa' 가 가장 앞");
            assertEquals(BUILTIN.entries("minecraft:wolf_variant").size() + 1, wolves.size());
            assertNotNull(r.data("minecraft:wolf_variant", "extra:aaa"));
            assertFalse(r.entries("minecraft:painting_variant").contains("extra:broken"), "모양이 틀린 항목은 뺀다");
            var sharp = r.data("minecraft:enchantment", "minecraft:sharpness");
            assertNotNull(sharp, "데이터 팩이 덮어쓴 바닐라 항목은 데이터째");
            assertEquals(7, sharp.tags().get("max_level"), "숫자 종류도 바닐라 코덱처럼 int");
            assertNull(r.data("minecraft:enchantment", "minecraft:smite"));
            assertEquals(7, m.loot().registries().enchantment("minecraft:sharpness").maxLevel(), "전리품·마법 부여대도 덮어쓴 정의를 본다");
            // 숲에서는 같은 우선순위의 woods 와 extra:aaa 중 하나
            assertTrue(java.util.List.of(0, wolves.indexOf("minecraft:woods")).contains(org.domi.furnace.server.entity.WolfVariantArmorTest.wolfIn("minecraft:forest")));
            assertEquals(wolves.indexOf("minecraft:pale"), org.domi.furnace.server.entity.WolfVariantArmorTest.wolfIn("minecraft:plains"));
        }
        assertEquals(BUILTIN.entries("minecraft:wolf_variant"), RegistrySet.current().entries("minecraft:wolf_variant"));
    }

    @Test
    void disabledEnchantmentNeverSelectedForTable() throws Exception {
        assumeVanilla();
        LootRegistries regs = org.domi.furnace.server.loot.VanillaChestLootTest.vanillaLoot().registries();
        boolean seen = false;
        for (long seed = 0; seed < 400 && !seen; seed++) {
            for (var e : Enchantments.selectForTable(new XoroshiroRandomSource(seed), new LootStack("minecraft:diamond_sword", 1), 30, regs)) {
                if (e.id().equals("minecraft:sharpness")) seen = true;
            }
        }
        assertTrue(seen, "끄기 전에는 나온다");
        EnchantmentToggles.disable("test", "minecraft:sharpness");
        for (long seed = 0; seed < 400; seed++) {
            for (var e : Enchantments.selectForTable(new XoroshiroRandomSource(seed), new LootStack("minecraft:diamond_sword", 1), 30, regs)) {
                assertNotEquals("minecraft:sharpness", e.id());
            }
        }
        EnchantmentToggles.removeOwner("test");
        assertFalse(EnchantmentToggles.isDisabled("minecraft:sharpness"));
    }

    @Test
    void togglesTrackOwners() {
        EnchantmentToggles.configure(List.of("minecraft:mending"));
        EnchantmentToggles.disable("A", "minecraft:mending");
        EnchantmentToggles.disable("A", "minecraft:unbreaking");
        assertFalse(EnchantmentToggles.enable("B", "minecraft:mending"));
        assertTrue(EnchantmentToggles.enable("A", "minecraft:mending"));
        assertTrue(EnchantmentToggles.isDisabled("minecraft:mending"), "설정이 끈 것은 남는다");
        EnchantmentToggles.removeOwner("A");
        assertEquals(java.util.Set.of("minecraft:mending"), EnchantmentToggles.disabled());
    }
}
