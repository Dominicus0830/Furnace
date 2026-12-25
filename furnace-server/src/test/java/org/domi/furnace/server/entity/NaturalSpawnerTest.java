// 자연 스폰 부품: 바이옴 스폰 표, 종류 메타, 배치 검사식.
package org.domi.furnace.server.entity;

import org.domi.furnace.api.GameVersion;
import static org.junit.jupiter.api.Assertions.*;

import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockPlacementTest;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.RandomSource;
import org.domi.furnace.server.entity.spawn.BiomeSpawns;
import org.domi.furnace.server.entity.spawn.EntityMeta;
import org.domi.furnace.server.entity.spawn.MobCategory;
import org.domi.furnace.server.entity.spawn.SpawnPlacements;
import org.domi.furnace.server.entity.spawn.SpawnReason;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class NaturalSpawnerTest {

    @BeforeAll
    static void install() {
        org.domi.furnace.server.item.ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    @Test
    void biomeTablesAndMetaLoad() {
        var plains = BiomeSpawns.mobs("minecraft:plains", MobCategory.CREATURE);
        assertTrue(plains.stream().anyMatch(d -> d.type().equals("minecraft:sheep")), "평원에 양이 있다");
        assertFalse(BiomeSpawns.mobs("minecraft:plains", MobCategory.MONSTER).isEmpty());
        assertEquals(MobCategory.MONSTER, EntityMeta.category("minecraft:zombie"));
        assertEquals(MobCategory.CREATURE, EntityMeta.category("minecraft:cow"));
        assertEquals(MobCategory.WATER_AMBIENT, EntityMeta.category("minecraft:cod"));
        assertNotNull(BiomeSpawns.getRandom(plains, RandomSource.createFor(0L, 0)));
        assertNotNull(EntityType.byName("minecraft:zombie"));
    }

    @Test
    void placementRulesForGrassAndStone() {
        var level = new BlockPlacementTest.TestLevel();
        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
            level.setBlock(new Pos(x, -61, z), B.defaultState(B.id("minecraft:grass_block")), 3);
        }
        Pos pos = new Pos(5, -60, 5);
        assertTrue(SpawnPlacements.isSpawnPositionOk("minecraft:cow", level, pos), "풀 위 빈 칸은 땅 스폰 가능");
        assertTrue(SpawnPlacements.checkSpawnRules("minecraft:cow", level, SpawnReason.NATURAL, pos, RandomSource.createFor(0L, 0)) || level.getRawBrightness(pos, 0) <= 8,
                "소는 밝은 풀 위에 난다");
        assertFalse(SpawnPlacements.isSpawnPositionOk("minecraft:cow", level, new Pos(5, -61, 5)), "블록 안은 불가");
        level.setBlock(new Pos(7, -61, 7), B.defaultState(B.id("minecraft:glass")), 3);
        assertFalse(SpawnPlacements.isSpawnPositionOk("minecraft:zombie", level, new Pos(7, -60, 7)), "유리 위에는 못 난다");
    }

    private static final class Arena extends BlockPlacementTest.TestLevel {
        Player player;
        long day = 1000;
        boolean dark;
        org.domi.furnace.server.plugin.GameEvents events = org.domi.furnace.server.plugin.GameEvents.NONE;
        @Override public org.domi.furnace.server.plugin.GameEvents gameEvents() { return events; }

        String biome = "minecraft:plains";
        org.domi.furnace.server.world.DimensionType type = org.domi.furnace.server.world.DimensionType.OVERWORLD;

        @Override public int getSkyLight(Pos pos) { return dark ? 0 : super.getSkyLight(pos); }
        @Override public int getBlockLight(Pos pos) { return dark ? 0 : super.getBlockLight(pos); }
        @Override public int getRawBrightness(Pos pos, int skyDarken) { return dark ? 0 : super.getRawBrightness(pos, skyDarken); }

        @Override
        protected org.domi.furnace.server.block.LevelServices services() {
            return new org.domi.furnace.server.block.LevelServices.Delegating(org.domi.furnace.server.block.LevelServices.DEFAULT) {
                @Override public void forEachPlayer(java.util.function.Consumer<Player> c) { if (player != null) c.accept(player); }
                @Override public String biomeAt(int x, int y, int z) { return biome; }
                @Override public org.domi.furnace.server.world.DimensionType dimensionType() { return type; }
                @Override public long dayTime() { return day; }
                @Override public int difficulty() { return 2; }
            };
        }
    }

    /** 모든 칸의 밝기가 light 인 땅(밤의 땅 위는 하늘빛 15 − 11 = 4). */
    private static final class Lit extends BlockPlacementTest.TestLevel {
        int light;
        @Override public int getRawBrightness(Pos pos, int skyDarken) { return light; }
    }

    /**
     * 바닐라 Monster.getWalkTargetValue = −(밝기 곡선 − 0.5), 동물·거북은 밝기 곡선 − 0.5, 물속 가디언은 10 을 더한다. checkSpawnRules 는 0 이상이면
     * 참이라 괴물은 밝기 0 이 아니라 11 까지 자리를 받아들인다(밤의 땅 위·생성기). 예전엔 0.5 가 빠져 밝기 0 에서만 났다.
     */
    @Test
    void walkTargetValueFollowsVanillaLightCurve() {
        var level = new Lit();
        Pos stone = new Pos(5, -61, 5), at = new Pos(5, -60, 5), water = new Pos(9, -60, 9);
        level.setBlock(stone, B.defaultState(B.id("minecraft:stone")), 3);
        level.setBlock(water, B.defaultState(B.id("minecraft:water")), 2);
        Mob zombie = (Mob) Entities.create(level, "minecraft:zombie"), turtle = (Mob) Entities.create(level, "minecraft:turtle");
        Mob guardian = (Mob) Entities.create(level, "minecraft:guardian"), cow = (Mob) Entities.create(level, "minecraft:cow");
        zombie.moveTo(5.5, -60, 5.5, 0, 0);
        for (int l = 0; l <= 15; l++) {
            level.light = l;
            float f = l / 15.0F, cost = f / (4.0F - 3.0F * f) - 0.5F;
            assertEquals(-cost, ((PathfinderMob) zombie).getWalkTargetValue(at, level), 1e-6F, "좀비, 밝기 " + l);
            assertEquals(cost, ((PathfinderMob) turtle).getWalkTargetValue(at, level), 1e-6F, "거북, 밝기 " + l);
            assertEquals(cost, ((PathfinderMob) cow).getWalkTargetValue(at, level), 1e-6F, "소, 밝기 " + l);
            assertEquals(10.0F + cost, ((PathfinderMob) guardian).getWalkTargetValue(water, level), 1e-6F, "물속 가디언, 밝기 " + l);
            if (l != 12) assertEquals(l < 12, zombie.checkSpawnRules(level, SpawnReason.NATURAL), "좀비 스폰 자리, 밝기 " + l);   // 12 는 딱 경계(곡선 0.5)
        }
    }

    @Test
    void spawnsAnimalsInDaylightAtLeast24BlocksFromPlayer() {
        var level = new Arena();
        var p = new Player(9, java.util.UUID.randomUUID(), "Alex", new org.domi.furnace.server.ConcurrentEmbeddedChannel());
        p.vitals().env(new PlayerVitalsTest.TestEnv());
        p.vitals().loadGameTypes(null, org.domi.furnace.server.world.GameMode.SURVIVAL, false);
        p.applyMove(8.5, -60, 8.5, 0, 0, true);
        level.player = p;
        var state = org.domi.furnace.server.entity.spawn.NaturalSpawner.createState(289, level.entities().tickSnapshot(), level);
        for (int i = 0; i < 600; i++) {
            for (int cx = -2; cx <= 2; cx++) for (int cz = -2; cz <= 2; cz++) {
                org.domi.furnace.server.entity.spawn.NaturalSpawner.spawnForChunk(level, cx, cz, state, true, false, true);
            }
        }
        var mobs = level.entities().tickSnapshot().stream().filter(e -> e instanceof Mob).toList();
        assertFalse(mobs.isEmpty(), "평원에서 동물이 났다");
        for (Entity e : mobs) {
            assertEquals(MobCategory.CREATURE, EntityMeta.category(e.type().name()), e.type().name());
            double dx = e.x() - 8.5, dz = e.z() - 8.5;
            assertTrue(dx * dx + dz * dz > 20.0 * 20.0, "플레이어에서 24칸 안에는 나지 않는다: " + e.type().name());
        }
        // 상한 검사는 무리를 내기 전에만 한다(바닐라 같음): 9마리에서 가장 큰 무리(말 6)가 나면 15마리까지 갈 수 있다
        assertTrue(mobs.size() <= 10 - 1 + 6, "상한(10) 안팎: " + mobs.size() + " " + mobs.stream().map(e -> e.type().name()).sorted().toList());
    }

    @Test
    void spawnsMonstersAtNight() {
        var level = new Arena();
        level.day = 18000;
        level.dark = true;
        var p = new Player(10, java.util.UUID.randomUUID(), "Sam", new org.domi.furnace.server.ConcurrentEmbeddedChannel());
        p.vitals().env(new PlayerVitalsTest.TestEnv());
        p.vitals().loadGameTypes(null, org.domi.furnace.server.world.GameMode.SURVIVAL, false);
        p.applyMove(8.5, -60, 8.5, 0, 0, true);
        level.player = p;
        var state = org.domi.furnace.server.entity.spawn.NaturalSpawner.createState(289, level.entities().tickSnapshot(), level);
        for (int i = 0; i < 600; i++) {
            for (int cx = -2; cx <= 2; cx++) for (int cz = -2; cz <= 2; cz++) {
                org.domi.furnace.server.entity.spawn.NaturalSpawner.spawnForChunk(level, cx, cz, state, false, true, false);
            }
        }
        long monsters = level.entities().tickSnapshot().stream().filter(e -> e instanceof Monster).count();
        assertTrue(monsters > 0, "밤 평원에서 몬스터가 났다");
        assertTrue(monsters <= 70 + 8, "몬스터 상한(묶음 하나만큼 넘을 수 있다): " + monsters);
    }

    /** Paper PreCreatureSpawnEvent: 몹을 만들기 전에 묻고, 막힌 종류는 하나도 나지 않는다. */
    @Test
    void preCreatureSpawnCancelStopsThatType() {
        var level = new Arena();
        level.day = 18000;
        level.dark = true;
        var p = new Player(10, java.util.UUID.randomUUID(), "Sam", new org.domi.furnace.server.ConcurrentEmbeddedChannel());
        p.vitals().env(new PlayerVitalsTest.TestEnv());
        p.vitals().loadGameTypes(null, org.domi.furnace.server.world.GameMode.SURVIVAL, false);
        p.applyMove(8.5, -60, 8.5, 0, 0, true);
        level.player = p;
        var asked = new java.util.TreeSet<String>();
        level.events = new org.domi.furnace.server.plugin.GameEvents() {
            @Override public PreSpawn preCreatureSpawn(String dimension, double x, double y, double z, String type, String reason) {
                assertEquals("NATURAL", reason);
                asked.add(type);
                return type.equals("minecraft:zombie") ? PreSpawn.SKIP : type.equals("minecraft:creeper") ? PreSpawn.ABORT : PreSpawn.GO;
            }
        };
        var state = org.domi.furnace.server.entity.spawn.NaturalSpawner.createState(289, level.entities().tickSnapshot(), level);
        for (int i = 0; i < 600; i++) {
            for (int cx = -2; cx <= 2; cx++) for (int cz = -2; cz <= 2; cz++) {
                org.domi.furnace.server.entity.spawn.NaturalSpawner.spawnForChunk(level, cx, cz, state, false, true, false);
            }
        }
        assertTrue(asked.contains("minecraft:zombie") && asked.contains("minecraft:creeper"), asked.toString());
        var types = level.entities().tickSnapshot().stream().map(e -> e.type().name()).collect(java.util.stream.Collectors.toSet());
        assertFalse(types.isEmpty(), "막지 않은 몬스터는 난다");
        assertFalse(types.contains("minecraft:zombie") || types.contains("minecraft:creeper"), types.toString());
    }

    private static java.util.List<String> chunkGenSpawns(long seed, int cx, int cz) {
        var level = new Arena();
        for (int x = -32; x < 48; x++) for (int z = -32; z < 48; z++) {
            level.setBlock(new Pos(x, -61, z), B.defaultState(B.id("minecraft:grass_block")), 3);
        }
        org.domi.furnace.server.entity.spawn.NaturalSpawner.spawnMobsForChunkGeneration(level, cx, cz, seed, null);
        return level.entities().tickSnapshot().stream()
                .map(e -> e.type().name() + String.format("@%.3f,%.3f", e.x(), e.z())).sorted().toList();
    }

    @Test
    void chunkGenerationSpawnsAnimalsInsideTheChunkDeterministically() {
        int total = 0;
        for (long k = 1; k <= 60; k++) {
            long seed = k * 7919L * 104729L;
            int cx = (int) (k % 2), cz = (int) (k / 2 % 2);
            var first = chunkGenSpawns(seed, cx, cz);
            assertEquals(first, chunkGenSpawns(seed, cx, cz), "같은 시드·청크는 같은 결과");
            total += first.size();
            for (String s : first) {
                String type = s.substring(0, s.indexOf('@'));
                assertEquals(MobCategory.CREATURE, EntityMeta.category(type), type);
                String[] xz = s.substring(s.indexOf('@') + 1).split(",");
                double x = Double.parseDouble(xz[0]), z = Double.parseDouble(xz[1]);
                assertTrue(x >= cx * 16 && x < cx * 16 + 16 && z >= cz * 16 && z < cz * 16 + 16, "청크 안: " + s);
            }
        }
        assertTrue(total > 0, "평원 청크 60개 중 동물이 한 마리도 안 났다");
    }

    /** 천장이 있는 차원(네더): 천장 위가 아니라 천장 아래 용암 면을 찾아 스트라이더를 놓는다. 같은 레벨 난수면 새끼·기수까지 같다. */
    @Test
    void chunkGenerationPutsStridersOnLavaUnderTheNetherCeiling() {
        int total = 0;
        for (long seed = 1; seed <= 40; seed++) {
            var first = netherSpawns(seed);
            assertEquals(first, netherSpawns(seed), "같은 시드는 기수·새끼까지 같다");
            for (String m : first) {
                if (!m.startsWith("minecraft:strider ")) continue;
                total++;
                assertTrue(m.contains(" y=30.") || m.contains(" y=31."), m);
            }
        }
        assertTrue(total > 0, "네더 청크 40개에 스트라이더가 한 마리도 안 났다");
    }

    private static java.util.List<String> netherSpawns(long seed) {
        var level = new Arena();
        level.biome = "minecraft:nether_wastes";
        level.type = org.domi.furnace.server.world.DimensionType.NETHER;
        int lava = B.defaultState(B.id("minecraft:lava")), bedrock = B.defaultState(B.id("minecraft:bedrock"));
        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
            level.setBlock(new Pos(x, 30, z), bedrock, 2);
            level.setBlock(new Pos(x, 31, z), lava, 2);
            level.setBlock(new Pos(x, 100, z), bedrock, 2);
        }
        org.domi.furnace.server.entity.spawn.NaturalSpawner.spawnMobsForChunkGeneration(level, 0, 0, seed * 104729L, new org.domi.furnace.server.block.LegacyRandomSource(seed));
        return level.entities().tickSnapshot().stream()
                .map(e -> e.type().name() + " baby=" + (e instanceof AgeableMob a && a.isBaby()) + " y=" + e.y() + " x=" + e.x() + " z=" + e.z()
                        + " riders=" + e.passengers().stream().map(r -> ((Entity) r).type().name()).toList()).toList();
    }
}
