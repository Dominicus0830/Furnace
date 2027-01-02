package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.papermc.paper.configuration.WorldConfiguration;
import io.papermc.paper.configuration.type.DespawnRange;
import io.papermc.paper.configuration.type.Duration;
import io.papermc.paper.configuration.type.number.IntOr;
import io.papermc.paper.util.MappingEnvironment;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Items;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Paper 월드 설정 전체 구역의 기본값(Paper 1.21.1 jar 의 필드 초기화 — javap 대조), 설정 형식 몸통, 매핑 환경, 엔티티 종류 고정 정보.
 */
class NmsPaperWorldConfigTest {

    private static FurnaceTestServer server;

    @BeforeAll
    static void start() {
        server = FurnaceTestServer.builder().start();
        Bukkit.setServer(CraftServer.INSTANCE);
    }

    @AfterAll
    static void stop() { server.close(); }

    private static WorldConfiguration config() {
        ServerLevel level = ((CraftWorld) Bukkit.getWorlds().get(0)).getHandle();
        return level.paperConfig();
    }

    /** Paper 전역 설정: 기본값은 Paper jar 그대로, 서버 설정과 같은 뜻의 칸(프록시·아이템 길이 제한)은 서버 값. */
    @Test
    void globalConfigurationMirrorsTheServer() {
        var g = io.papermc.paper.configuration.GlobalConfiguration.get();
        assertSame(g, io.papermc.paper.configuration.GlobalConfiguration.get());
        assertFalse(g.proxies.velocity.enabled);
        assertEquals("", g.proxies.velocity.secret);
        assertFalse(g.proxies.proxyProtocol);
        assertEquals(Integer.MAX_VALUE, g.itemValidation.displayName, "Furnace 기본은 길이 제한 없음(바닐라)");
        assertEquals(Integer.MAX_VALUE, g.itemValidation.book.title);
        assertEquals(2560, g.itemValidation.bookSize.pageMax.value().orElse(0));
        assertEquals(0.98, g.itemValidation.bookSize.totalMultiplier);
        assertEquals(29, g.version);
        assertEquals(5, g.misc.maxJoinsPerTick);
        assertEquals(20, g.playerAutoSave.maxPerTick(), "rate -1·maxPerTick -1 → 20");
        assertTrue(g.packetLimiter.allPackets.isEnabled());
        var recipe = g.packetLimiter.overrides.get(net.minecraft.network.protocol.game.ServerboundPlaceRecipePacket.class);
        assertEquals(io.papermc.paper.configuration.GlobalConfiguration.PacketLimiter.PacketLimit.ViolateAction.DROP, recipe.action());
        assertEquals(5.0, recipe.maxPacketRate());
        assertFalse(g.blockUpdates.disableNoteblockUpdates);
        var gson = net.kyori.adventure.text.serializer.gson.GsonComponentSerializer.gson();
        assertEquals("{\"translate\":\"multiplayer.disconnect.flying\"}", gson.serialize(g.messages.kick.flyingPlayer));
        assertEquals("{\"color\":\"red\",\"translate\":\"disconnect.exceeded_packet_rate\"}", gson.serialize(g.packetLimiter.kickMessage));

        var core = server.internals();
        String secretBefore = core.velocitySecret();
        var limitsBefore = core.connectionLimits();
        var props = new java.util.Properties();
        props.setProperty("proxy-protocol", "true");
        props.setProperty("limits.item.display-name", "100");
        props.setProperty("limits.item.book-page", "2000");
        props.setProperty("limits.item.book-author", "16");
        core.proxyAndLimits("s3cret", org.domi.furnace.server.net.ConnectionLimits.fromProperties(props, w -> { }));
        try {
            var c = io.papermc.paper.configuration.GlobalConfiguration.furnaceCurrent();
            assertTrue(c.proxies.velocity.enabled);
            assertEquals("s3cret", c.proxies.velocity.secret);
            assertTrue(c.proxies.proxyProtocol);
            assertEquals(100, c.itemValidation.displayName);
            assertEquals(Integer.MAX_VALUE, c.itemValidation.loreLine);
            assertEquals(2000, c.itemValidation.book.page);
            assertEquals(16, c.itemValidation.book.author);
            assertEquals(Bukkit.getOnlineMode() || true, c.proxies.isProxyOnlineMode(), "Velocity 켜짐 + 프록시 정품 인증(기본 참)");
        } finally {
            core.proxyAndLimits(secretBefore, limitsBefore);
        }
    }

    @Test
    void sectionsHavePaperDefaults() {
        WorldConfiguration c = config();
        var b = c.entities.behavior;
        assertEquals(-1, b.experienceMergeMaxValue);
        assertEquals(0.5, b.babyZombieMovementModifier);
        assertEquals(72000, b.playerInsomniaStartTicks);
        assertEquals(119, b.phantomsSpawnAttemptMaxSeconds);
        assertEquals(0.2, b.pillagerPatrols.spawnChance);
        assertEquals(12000, b.pillagerPatrols.spawnDelay.ticks);
        assertEquals(5, b.pillagerPatrols.start.day);
        assertEquals(List.of(Difficulty.HARD), b.doorBreakingDifficulty.get(EntityType.ZOMBIE));
        assertEquals(List.of(Difficulty.HARD), b.doorBreakingDifficulty.get(EntityType.ZOMBIFIED_PIGLIN));
        assertEquals(List.of(Difficulty.NORMAL, Difficulty.HARD), b.doorBreakingDifficulty.get(EntityType.VINDICATOR));
        assertEquals(5, b.doorBreakingDifficulty.size());
        assertEquals(5, c.environment.waterOverLavaFlowSpeed);
        assertEquals(4.0, c.environment.voidDamageAmount.doubleValue());
        assertFalse(c.environment.netherCeilingVoidDamageHeight.enabled());
        assertEquals(30, c.environment.fireTickDelay);
        assertEquals(65536, c.environment.maxBlockTicks);
        assertEquals(20, c.environment.frostedIce.delay.min);
        assertTrue(c.environment.treasureMaps.findAlreadyDiscoveredLootTable.or(true));
        assertEquals(8, c.collisions.maxEntityCollisions);
        assertEquals(3, c.maxGrowthHeight.cactus);
        assertEquals(16, c.maxGrowthHeight.bamboo.max);
        assertEquals(24, c.chunks.maxAutoSaveChunksPerTick);
        assertEquals(10L * 20, c.chunks.delayChunkUnloadsBy.ticks());
        assertEquals(-1, c.chunks.entityPerChunkSaveLimit.getInt(EntityType.ARROW));
        assertEquals(-1, c.chunks.entityPerChunkSaveLimit.getInt(EntityType.ZOMBIE), "없는 종류도 -1(defaultReturnValue)");
        assertEquals(Integer.valueOf(40), c.tickRates.sensor.get(EntityType.VILLAGER, "secondarypoisensor"));
        assertEquals(Integer.valueOf(-1), c.tickRates.behavior.get(EntityType.VILLAGER, "validatenearbypoi"));
        assertEquals(-1L, c.featureSeeds.features.getLong(new Object()));
        assertEquals(12 * 3600L, c.lootables.refreshMin.seconds());
        assertEquals(2 * 86400L, c.lootables.refreshMax.seconds());
        assertFalse(c.lootables.restrictPlayerRelootTime.value().isPresent());
        assertSame(WorldConfiguration.Misc.RedstoneImplementation.VANILLA, c.misc.redstoneImplementation);
        assertEquals(2, c.commandBlocks.permissionsLevel);
        assertTrue(c.hopper.cooldownWhenFull);
        assertEquals(128, c.maps.itemFrameCursorLimit);
        assertEquals(600, c.fishingTimeRange.maximum);
        assertTrue(c.unsupportedSettings.fixInvulnerableEndCrystalExploit);
        assertFalse(c.anticheat.obfuscation.items.hideItemmeta);
    }

    @Test
    void spawningDefaultsUseVanillaCategories() {
        var s = config().entities.spawning;
        assertEquals(1200, s.nonPlayerArrowDespawnRate.value(), "Spigot arrow-despawn-rate 기본 = 바닐라 화살 1200틱");
        assertEquals(7, s.spawnLimits.size(), "MISC 를 뺀 분류");
        assertEquals(-1, s.spawnLimits.getInt(MobCategory.MONSTER));
        assertFalse(s.spawnLimits.containsKey(MobCategory.MISC));
        assertEquals(8, s.despawnRanges.size());
        assertSame(DespawnRange.Shape.ELLIPSOID, s.despawnRangeShape);
        assertEquals(300, s.altItemDespawnRate.items.getInt(Items.COBBLESTONE));
        assertEquals(32, s.duplicateUuid.safeRegenDeleteRange);
        assertEquals(70.0, s.slimeSpawnHeight.surfaceBiome.maximum);
        assertEquals(75, s.wanderingTrader.spawnChanceMax);
        // 몬스터 사라짐: 바닐라 128(멀리) / 32(가까이) — 타원체에서 수평 128 밖이면 사라진다.
        var monster = s.despawnRanges.get(MobCategory.MONSTER);
        assertTrue(monster.hard().shouldDespawn(DespawnRange.Shape.ELLIPSOID, 129 * 129, 0, 0, 0));
        assertFalse(monster.hard().shouldDespawn(DespawnRange.Shape.ELLIPSOID, 127 * 127, 0, 0, 0));
        assertTrue(monster.soft().shouldDespawn(DespawnRange.Shape.CYLINDER, 0, 0, 0, 33));
        assertEquals(64, MobCategory.WATER_AMBIENT.getDespawnDistance());
    }

    @Test
    void configTypesBehaveLikePaper() {
        assertEquals(5, IntOr.Default.USE_DEFAULT.or(5));
        assertEquals(7, new IntOr.Default(java.util.OptionalInt.of(7)).or(5));
        assertTrue(new IntOr.Disabled(java.util.OptionalInt.of(3)).test(v -> v == 3));
        assertEquals(130, Duration.of("1m 30s").seconds(), "Paper 식: 마지막 글자가 단위, 숫자만 모아 130초");
        assertEquals(90, Duration.of("1.5m").seconds());
        assertEquals(0, Duration.of("xs").seconds());
        assertEquals("Duration{seconds=60, value='1m'}", Duration.of("1m").toString());
    }

    @Test
    void mappingEnvironmentIsMojangWithoutReobfMappings() {
        assertFalse(MappingEnvironment.reobf(), "Mojang 이름 런타임");
        assertFalse(MappingEnvironment.hasMappings(), "Furnace 는 Spigot 이름 매핑 파일을 싣지 않는다");
        assertEquals("v1_21_R5", MappingEnvironment.LEGACY_CB_VERSION);
    }

    @Test
    void entityTypeFixedInfoComesFromTheServer() {
        assertSame(MobCategory.MONSTER, EntityType.ZOMBIE.getCategory());
        assertSame(MobCategory.CREATURE, EntityType.ALLAY.getCategory());
        assertSame(MobCategory.MISC, EntityType.PLAYER.getCategory());
        assertFalse(EntityType.PLAYER.canSummon());
        assertFalse(EntityType.ZOMBIE.canSpawnFarFromPlayer());
        assertTrue(EntityType.AREA_EFFECT_CLOUD.fireImmune());
    }
}
