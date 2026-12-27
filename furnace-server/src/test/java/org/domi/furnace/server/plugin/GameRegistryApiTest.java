// D2(불만 표 27·32·37번): 부트스트랩 게임 레지스트리 훅(늑대·그림 변종, 마법부여, JSON 항목, 태그 더하기)이 동기화 레지스트리에
// 데이터째 실리는지, 그리고 켜질 때 건 게임 규칙·마법부여 끄기·난이도 프로필이 플러그인이 꺼지면 정리되는지.
package org.domi.furnace.server.plugin;

import org.domi.furnace.api.GameVersion;
import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.TestServers;
import org.domi.furnace.server.data.DataPackManager;
import org.domi.furnace.server.data.DynamicRegistries;
import org.domi.furnace.server.loot.EnchantmentToggles;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.domi.furnace.server.world.Difficulty;
import org.domi.furnace.server.world.DifficultyModifiers;
import org.domi.furnace.server.world.GameMode;
import org.domi.furnace.server.world.storage.LevelData;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GameRegistryApiTest {

    private static final String P = "org.domi.furnace.server.plugin.TestGameBoots$";

    @TempDir Path tmp;
    private FurnaceSchedulerImpl sched;
    private ServerCore core;
    private PluginHost host;
    private DataPackManager packs;

    @BeforeEach
    void setUp() {
        TestGameBoots.badKey = null;
        EnchantmentToggles.reset();
        sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        core = TestServers.core(tmp, sched);
    }

    @AfterEach
    void tearDown() throws Exception {
        if (host != null) {
            host.pluginsImpl().disableAll();
            host.pluginsImpl().closeAll();
            host.close();
        }
        if (packs != null) packs.close();
        sched.close();
        EnchantmentToggles.reset();
        DifficultyModifiers.reset();
        TestServers.drainIoPools();
    }

    private PluginBootstrapper boot() throws IOException {
        Path dir = tmp.resolve("plugins");
        PluginBootstrapTest.jar(dir.resolve("game.jar"), "name: Game\nversion: 1\nmain: " + P + "Game\nbootstrapper: " + P + "GameBoot\n", Map.of());
        return PluginBootstrapper.bootstrap(dir);
    }

    private DataPackManager start(PluginBootstrapper boot) {
        LevelData level = LevelData.create("world", 1L, true, false, GameMode.SURVIVAL, false, Difficulty.EASY, List.of(), List.of());
        RegistrySet base = boot.collectGameRegistries(RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt"));   // FurnaceMain 과 같은 순서
        packs = DataPackManager.start(null, tmp.resolve("world"), level, base,
                true, List.of(), List.of(), boot.dataPackHooks());
        return packs;
    }

    @Test
    void bootstrapEntriesJoinSyncedRegistriesWithData() throws Exception {
        PluginBootstrapper boot = boot();
        start(boot);
        RegistrySet regs = RegistrySet.current();
        assertSame(packs.dynamicRegistries().registries(), regs, "읽은 레지스트리가 접속자에게 보낼 것으로 걸린다");

        // 갑옷 장식 재료: 경로 순서(moon 은 lapis 와 netherite 사이) — 바닐라 번호가 뒤로 밀린다
        List<String> materials = regs.entries("minecraft:trim_material");
        assertEquals(List.of("minecraft:amethyst", "minecraft:copper", "minecraft:diamond", "minecraft:emerald", "minecraft:gold", "minecraft:iron",
                "minecraft:lapis", "game:moon", "minecraft:netherite", "minecraft:quartz", "minecraft:redstone"), materials);
        assertNull(regs.data("minecraft:trim_material", "minecraft:quartz"), "바닐라 항목은 데이터 없이");
        var moon = regs.data("minecraft:trim_material", "game:moon");
        assertNotNull(moon, "플러그인 항목은 데이터째");
        assertEquals("moon", moon.getString("asset_name"));
        assertEquals(0.15F, moon.tags().get("item_model_index"));
        assertEquals("plugin:Game", packs.dynamicRegistries().source("minecraft:trim_material", "game:moon"));

        // 같은 훅의 바이옴(W2)은 바닐라 뒤에 붙은 채 데이터 팩 레지스트리 세트에도 남는다
        List<String> biomes = regs.entries("minecraft:worldgen/biome");
        assertEquals("game:glow", biomes.get(biomes.size() - 1));
        assertNotNull(regs.data("minecraft:worldgen/biome", "game:glow"));

        // 남의 namespace 키는 거절
        assertNotNull(TestGameBoots.badKey);
        assertFalse(materials.contains("other:moon"));
        assertNotNull(TestGameBoots.builtin, "1.20.1 의 마법부여는 게임에 박혀 있어 더할 수 없다");

        // 태그 더하기: 데이터 팩 태그 끝에 붙는다
        int[] discs = packs.tags().ids("minecraft:item", "minecraft:music_discs");
        assertNotNull(discs);
        assertEquals("minecraft:stick", org.domi.furnace.server.item.ItemContext.name("minecraft:item", discs[discs.length - 1]));
        assertEquals(1, packs.tags().ids("minecraft:enchantment", "game:swords").length);

        // 정의 보기(NMS 호환용)
        var api = new GameRegistriesImpl();
        assertEquals(new org.domi.furnace.api.registry.PaintingVariant(4, 2, "minecraft:fighters"), api.paintingVariant("minecraft:fighters").orElseThrow());
        assertTrue(api.paintingVariant("minecraft:nope").isEmpty());
        for (String id : regs.entries("minecraft:trim_material")) {
            if (id.startsWith("game:")) assertTrue(api.definitionJson("trim_material", id).orElseThrow().contains("moon"));
        }

        packs.close();
        packs = null;
        assertFalse(RegistrySet.current().entries("minecraft:trim_material").contains("game:moon"), "닫으면 내장 목록으로 돌아간다");
    }

    /** 마법부여 정의는 게임에 박힌 1.20.1 값(바닐라 SharpnessEnchantment: DamageEnchantment, 희귀도 COMMON, 비용 1+11(단계-1), 최대 +20). */
    @Test
    void enchantmentDefinitionsComeFromTheBuiltInList() {
        org.domi.furnace.server.item.ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
        var api = new GameRegistriesImpl();
        var sharp = api.enchantment("sharpness").orElseThrow();
        assertEquals(5, sharp.maxLevel());
        assertEquals(10, sharp.weight());
        assertEquals(1, sharp.anvilCost());
        assertEquals(1 + 11 * 4, sharp.minCost().at(5));
        assertEquals(1 + 11 * 4 + 20, sharp.maxCost().at(5));
        assertEquals(java.util.Set.of("minecraft:smite", "minecraft:bane_of_arthropods"), java.util.Set.copyOf(sharp.exclusiveSet()));
        assertTrue(sharp.primaryItems().contains("minecraft:iron_sword") && !sharp.primaryItems().contains("minecraft:iron_axe"), "부여대는 검만");
        assertTrue(sharp.supportedItems().contains("minecraft:iron_axe"), "모루는 도끼도");
        for (String id : org.domi.furnace.server.loot.Enchantment.VANILLA.keySet()) assertTrue(api.enchantment(id).isPresent(), id);
        assertTrue(api.enchantment("minecraft:density").isEmpty(), "1.21 부터");
    }

    @Test
    void runtimeStateIsCleanedUpWhenPluginDisabled() throws Exception {
        PluginBootstrapper boot = boot();
        start(boot);
        core.dataPacks(packs);
        host = new PluginHost(core, boot.directory());
        host.pluginsImpl().loadAll(boot);
        host.pluginsImpl().enableAll();
        FurnacePlugin game = host.plugins().plugin("Game");
        assertTrue(game.isEnabled());

        // 게임 규칙: 이름에 namespace 가 붙고 /gamerule 아래에 생긴다
        var gamerule = core.commands().getDispatcher().getRoot().getChild("gamerule");
        assertNotNull(gamerule.getChild("game:pvpArena"));
        assertNotNull(gamerule.getChild("game:lives"));
        assertEquals(true, host.gameRules().get(TestGameBoots.pvp));
        host.gameRules().set(TestGameBoots.lives, 7);
        assertEquals(7, core.gameRules().getInt("game:lives"));
        assertTrue(host.gameRules().names().contains("game:lives"));
        assertEquals(3, host.gameRules().defaultValue(TestGameBoots.lives), "등록 때 정한 기본값");
        assertEquals(10, host.gameRules().defaultValue(org.domi.furnace.api.world.GameRule.integer("spawnRadius")));
        assertThrows(IllegalArgumentException.class, () -> host.gameRules().defaultValue(org.domi.furnace.api.world.GameRule.bool("nope")));
        assertThrows(IllegalArgumentException.class, () -> host.gameRules().registerBoolean(game, "other:x", false), "남의 namespace");
        assertThrows(IllegalArgumentException.class, () -> host.gameRules().registerBoolean(game, "pvpArena", false), "같은 이름 두 번");

        // 마법부여 끄기·난이도 프로필
        assertTrue(host.gameRegistries().isEnchantmentDisabled("minecraft:mending"));
        assertThrows(IllegalArgumentException.class, () -> host.gameRegistries().disableEnchantment(game, "minecraft:nope"));
        assertEquals("game:brutal", host.difficulty().profile().key());
        assertEquals(Difficulty.HARD, core.levelData().difficulty, "클라에는 base 가 보인다");
        assertEquals(2.0F, DifficultyModifiers.playerDamage());
        assertEquals(1.5F, DifficultyModifiers.local());
        assertEquals(2, boot.tagAdditions().size(), "태그 더하기 두 건");

        host.pluginsImpl().disable(game);
        assertNull(gamerule.getChild("game:pvpArena"), "꺼지면 /gamerule 에서 빠진다");
        assertNull(core.gameRules().rule("game:lives"));
        assertEquals("7", core.gameRules().toStrings().get("game:lives"), "값은 level.dat 에 남는다");
        assertFalse(EnchantmentToggles.isDisabled("minecraft:mending"));
        assertNull(core.difficultyProfile());
        assertEquals(1.0F, DifficultyModifiers.playerDamage());
        assertEquals(Difficulty.HARD, core.levelData().difficulty, "난이도(base)는 그대로 둔다");
        assertEquals(List.of(), boot.tagAdditions(), "태그 몫은 다음 리로드부터 빠진다");
    }

    @Test
    void difficultyCommandDropsProfile() {
        var profile = new org.domi.furnace.api.world.DifficultyProfile("x:soft", org.domi.furnace.api.world.Difficulty.EASY, 0.5F, 1.0F);
        core.setDifficultyProfile("X", profile);
        assertEquals(Difficulty.EASY, core.levelData().difficulty);
        assertEquals(0.5F, DifficultyModifiers.playerDamage());
        assertFalse(core.clearDifficultyProfile("Y"), "남의 프로필은 내리지 않는다");
        core.setDifficulty(Difficulty.NORMAL, true);
        assertNull(core.difficultyProfile(), "/difficulty 는 바닐라 프로필로 돌린다");
        assertEquals(1.0F, DifficultyModifiers.playerDamage());
    }

    @Test
    void dynamicRegistriesFallBackToBuiltinWithoutData() {
        DynamicRegistries d = DynamicRegistries.load(RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt"), null, List.of());
        for (String r : DynamicRegistries.DATA_DRIVEN) {
            assertEquals(RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt").entries(r), d.registries().entries(r), r);
            assertFalse(d.registries().hasData(r));
        }
    }
}
