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
import org.domi.furnace.server.loot.EnchantmentToggles;
import org.domi.furnace.server.loot.Enchantments;
import org.domi.furnace.server.loot.LootRegistries;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.net.io.nbt.NbtList;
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
        Assumptions.assumeTrue(Files.isDirectory(VANILLA.resolve("data/minecraft/trim_material")), "로컬 바닐라 데이터 없음");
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
        assertArrayEquals(new byte[] {1, 2}, (byte[]) c.tags().get("bytes"));
        assertArrayEquals(new int[] {100000, 200000}, (int[]) c.tags().get("ints"));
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

    /** 게임 시작 패킷의 레지스트리 묶음: 바닐라 항목도 내용까지, 더한 항목은 맨 뒤 번호로. */
    @Test
    void networkCodecCarriesEveryEntryWithItsNumber() {
        NbtCompound d = new NbtCompound();
        d.putFloat("exhaustion", 0.1F);
        List<String> ids = new java.util.ArrayList<>(BUILTIN.entries("minecraft:damage_type"));
        ids.add("x:y");
        RegistrySet set = BUILTIN.with("minecraft:damage_type", ids, java.util.Map.of("x:y", d));
        NbtCompound root = set.networkCodec();
        assertEquals(java.util.Set.copyOf(org.domi.furnace.server.net.registry.RegistryCodec.NETWORKABLE), root.tags().keySet());
        NbtCompound registry = root.getCompound("minecraft:damage_type");
        assertEquals("minecraft:damage_type", registry.getString("type"));
        NbtList value = (NbtList) registry.tags().get("value");
        assertEquals(ids.size(), value.size());
        for (int i = 0; i < ids.size(); i++) {
            NbtCompound e = (NbtCompound) value.get(i);
            assertEquals(ids.get(i), e.getString("name"));
            assertEquals(i, e.getInt("id"));
        }
        assertEquals(0.1F, ((NbtCompound) value.get(ids.size() - 1)).getCompound("element").getFloat("exhaustion"));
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
            // 채팅 유형: 바닐라 7개(데이터 없이) + Paper 가 바닐라 팩에 더한 paper:raw(데이터 실음). 순서는 ResourceLocation 순(경로 먼저) —
            // "raw" 가 msg_command_outgoing 과 say_command 사이(Paper 와 같다)
            String ct = "minecraft:chat_type";
            List<String> expected = new java.util.ArrayList<>(BUILTIN.entries(ct));
            expected.add(expected.indexOf("minecraft:say_command"), "paper:raw");
            assertEquals(expected, d.registries().entries(ct));
            for (String e : BUILTIN.entries(ct)) assertEquals(null, d.registries().data(ct, e), e);
            NbtCompound raw = d.registries().data(ct, "paper:raw");
            assertEquals("%s", raw.getCompound("chat").getString("translation_key"));
            assertEquals("vanilla", d.source(ct, "paper:raw"));
            assertEquals(BUILTIN.registryKeys(), d.registries().registryKeys(), "레지스트리 순서도 그대로");
            assertEquals("vanilla", d.source("minecraft:trim_material", "minecraft:gold"));
        }
    }

    @Test
    void worldDatapackAddsAndOverridesEntries() throws Exception {
        assumeVanilla();
        Path world = tmp.resolve("world");
        Path pack = world.resolve("datapacks/extra");
        write(pack.resolve("pack.mcmeta"), "{\"pack\":{\"pack_format\":15,\"description\":\"x\"}}");
        String gold = Files.readString(VANILLA.resolve("data/minecraft/trim_material/gold.json"));
        write(pack.resolve("data/extra/trim_material/aaa.json"), gold);
        write(pack.resolve("data/extra/trim_pattern/broken.json"), "{\"asset_id\":\"extra:broken\"}");
        write(pack.resolve("data/minecraft/trim_material/gold.json"), gold.replace("\"item_model_index\": 0.6", "\"item_model_index\": 0.65"));
        LevelData level = LevelData.create("world", 1L, true, false, GameMode.SURVIVAL, false, Difficulty.EASY, List.of(), List.of());
        try (DataPackManager m = DataPackManager.start(VANILLA, world, level, BUILTIN, true, List.of("vanilla"), List.of())) {
            RegistrySet r = RegistrySet.current();
            String tm = "minecraft:trim_material";
            List<String> materials = r.entries(tm);
            assertEquals("extra:aaa", materials.get(0), "경로 'aaa' 가 가장 앞");
            assertEquals(BUILTIN.entries(tm).size() + 1, materials.size());
            assertNotNull(r.data(tm, "extra:aaa"));
            assertFalse(r.entries("minecraft:trim_pattern").contains("extra:broken"), "모양이 틀린 항목은 뺀다");
            var changed = r.data(tm, "minecraft:gold");
            assertNotNull(changed, "데이터 팩이 덮어쓴 바닐라 항목은 데이터째");
            assertEquals(0.65F, changed.tags().get("item_model_index"), "숫자 종류도 바닐라 코덱처럼 float");
            assertNull(r.data(tm, "minecraft:iron"));
        }
        assertEquals(BUILTIN.entries("minecraft:trim_material"), RegistrySet.current().entries("minecraft:trim_material"));
    }

    @Test
    void disabledEnchantmentNeverSelectedForTable() throws Exception {
        LootRegistries regs = org.domi.furnace.server.loot.VanillaChestLootTest.vanillaLoot().registries();
        boolean seen = false;
        for (long seed = 0; seed < 400 && !seen; seed++) {
            for (var e : Enchantments.selectForTable(new XoroshiroRandomSource(seed), "minecraft:diamond_sword", 30, regs)) {
                if (e.id().equals("minecraft:sharpness")) seen = true;
            }
        }
        assertTrue(seen, "끄기 전에는 나온다");
        EnchantmentToggles.disable("test", "minecraft:sharpness");
        for (long seed = 0; seed < 400; seed++) {
            for (var e : Enchantments.selectForTable(new XoroshiroRandomSource(seed), "minecraft:diamond_sword", 30, regs)) {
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
