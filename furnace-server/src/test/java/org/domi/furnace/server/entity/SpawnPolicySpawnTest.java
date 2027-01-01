// 스폰 정책(E3)을 실제 스폰 루프(NaturalSpawner.spawnForChunk)에 걸어 본다: 월드 상한 0, 플레이어 상한 0, 조건 필터, 아무것도 안 걸면 바닐라처럼 난다.
// 동물 스폰 끔(플러그인 setSpawnFlags) 와 같이 쓰이는 flags(spawnFriendlies=false)도 같은 루프로 확인한다 — 동물 종류는 한 마리도 나지 않는다.
package org.domi.furnace.server.entity;

import org.domi.furnace.api.GameVersion;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.UUID;
import org.domi.furnace.server.block.BlockPlacementTest;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.entity.spawn.EntityMeta;
import org.domi.furnace.server.entity.spawn.MobCategory;
import org.domi.furnace.server.entity.spawn.NaturalSpawner;
import org.domi.furnace.server.entity.spawn.WorldSpawnPolicy;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class SpawnPolicySpawnTest {

    @BeforeAll
    static void install() {
        org.domi.furnace.server.item.ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    private static final class Arena extends BlockPlacementTest.TestLevel {
        Player player;
        long day = 1000;
        boolean dark;
        org.domi.furnace.server.config.game.GameValues game = org.domi.furnace.server.config.game.GameValues.DEFAULT;

        @Override public org.domi.furnace.server.config.game.GameValues game() { return game; }

        @Override public int getSkyLight(Pos pos) { return dark ? 0 : super.getSkyLight(pos); }
        @Override public int getBlockLight(Pos pos) { return dark ? 0 : super.getBlockLight(pos); }
        @Override public int getRawBrightness(Pos pos, int skyDarken) { return dark ? 0 : super.getRawBrightness(pos, skyDarken); }

        @Override
        protected org.domi.furnace.server.block.LevelServices services() {
            return new org.domi.furnace.server.block.LevelServices.Delegating(org.domi.furnace.server.block.LevelServices.DEFAULT) {
                @Override public void forEachPlayer(java.util.function.Consumer<Player> c) { if (player != null) c.accept(player); }
                @Override public String biomeAt(int x, int y, int z) { return "minecraft:plains"; }
                @Override public long dayTime() { return day; }
                @Override public int difficulty() { return 2; }
            };
        }
    }

    private static Arena arena(boolean night) {
        var level = new Arena();
        if (night) {
            level.day = 18000;
            level.dark = true;
        }
        var p = new Player(9, UUID.randomUUID(), "Alex", new org.domi.furnace.server.ConcurrentEmbeddedChannel());
        p.vitals().env(new PlayerVitalsTest.TestEnv());
        p.vitals().loadGameTypes(null, org.domi.furnace.server.world.GameMode.SURVIVAL, false);
        p.applyMove(8.5, -60, 8.5, 0, 0, true);
        level.player = p;
        return level;
    }

    /** 몹을 낼 때까지 청크를 돌려 본다(animals/enemies 플래그와 정책을 준다). */
    private static List<Entity> spawn(Arena level, WorldSpawnPolicy policy, boolean friendlies, boolean enemies, int rounds) {
        var state = NaturalSpawner.createState(289, level.entities().tickSnapshot(), level, policy);
        for (int i = 0; i < rounds; i++) {
            for (int cx = -2; cx <= 2; cx++) for (int cz = -2; cz <= 2; cz++) {
                NaturalSpawner.spawnForChunk(level, cx, cz, state, friendlies, enemies, friendlies);
            }
        }
        // 아기 좀비가 확률로 만들어 타는 닭(Zombie.finishFinalizeSpawn, 바닐라 동작)은 스폰 루프가 고른 종류가 아니라 기수 탈것이다 — 센 것에서 뺀다
        return level.entities().tickSnapshot().stream().filter(e -> e instanceof Mob && !e.isVehicle()).toList();
    }

    @Test
    void noPolicyBehavesLikeVanilla() {
        var level = arena(false);
        var mobs = spawn(level, new WorldSpawnPolicy(), true, false, 600);
        assertFalse(mobs.isEmpty(), "정책이 없으면 평원에서 동물이 난다");
        assertTrue(mobs.size() <= 10 - 1 + 6, "바닐라 상한(10) 안팎: " + mobs.size());
        // null 정책(옛 시험·도구 경로)도 같다
        var level2 = arena(false);
        assertFalse(spawn(level2, null, true, false, 600).isEmpty());
    }

    @Test
    void categoryCapZeroStopsThatCategoryOnly() {
        var policy = new WorldSpawnPolicy();
        policy.setCap(MobCategory.CREATURE, 0);
        assertTrue(spawn(arena(false), policy, true, false, 600).isEmpty(), "동물 상한 0 이면 한 마리도 안 난다");
        // 몬스터는 영향 없음(밤)
        var mobs = spawn(arena(true), policy, true, true, 600);
        assertTrue(mobs.stream().anyMatch(e -> EntityMeta.category(e.type().name()) == MobCategory.MONSTER), "밤에는 몬스터가 난다");
        for (Entity e : mobs) assertNotEquals(MobCategory.CREATURE, EntityMeta.category(e.type().name()), e.type().name());
    }

    @Test
    void lowerWorldCapKeepsCountNearTheCap() {
        var policy = new WorldSpawnPolicy();
        policy.setCap(MobCategory.CREATURE, 2);
        // 2*289/289 = 2 — 상한은 무리를 내기 전에만 본다: 가장 큰 무리(말 6)까지 넘을 수 있다
        var mobs = spawn(arena(false), policy, true, false, 600);
        assertFalse(mobs.isEmpty());
        assertTrue(mobs.size() <= 2 - 1 + 6, "상한 2 안팎: " + mobs.size());
    }

    @Test
    void playerCapZeroForOnePlayerBlocksSpawnsNearThem() {
        var level = arena(false);
        var policy = new WorldSpawnPolicy();
        policy.setPlayerCap(level.player.uuid(), MobCategory.CREATURE, 0);
        assertTrue(spawn(level, policy, true, false, 600).isEmpty(), "그 플레이어 근처 동물 스폰 상한 0");
        // 같은 정책의 다른 사람에게는 영향이 없다 — 이 플레이어를 다른 UUID 로 바꾸면 난다
        var other = arena(false);
        assertFalse(spawn(other, policy, true, false, 600).isEmpty());
    }

    @Test
    void filterSelectsWhatSpawns() {
        var level = arena(false);
        var policy = new WorldSpawnPolicy();
        java.util.concurrent.atomic.AtomicInteger asked = new java.util.concurrent.atomic.AtomicInteger();
        policy.addFilter("test", () -> true, (cat, type, dim, x, y, z, biome, nearest) -> {
            asked.incrementAndGet();
            assertEquals("minecraft:plains", biome);
            assertEquals(MobCategory.CREATURE, cat);
            assertEquals(level.player.uuid(), nearest);
            return type.equals("minecraft:sheep");
        });
        var mobs = spawn(level, policy, true, false, 1200);
        assertFalse(mobs.isEmpty(), "양은 난다");
        assertTrue(asked.get() > 0);
        for (Entity e : mobs) assertEquals("minecraft:sheep", e.type().name());
        // 아무것도 허락하지 않으면 한 마리도 안 난다
        var none = new WorldSpawnPolicy();
        none.addFilter("test", () -> true, (cat, type, dim, x, y, z, biome, nearest) -> false);
        assertTrue(spawn(arena(false), none, true, false, 600).isEmpty());
    }

    @Test
    void spawnAnimalsFalseFlagSpawnsNoAnimalsButMonstersStillSpawn() {
        // 동물 스폰 끔(플러그인 setSpawnFlags): spawnForChunk 의 spawnFriendlies=false — 바닐라와 같이 친화 종류(동물·물 동물·박쥐)는 고르지 않는다
        var day = arena(false);
        assertTrue(spawn(day, new WorldSpawnPolicy(), false, true, 600).stream()
                .noneMatch(e -> EntityMeta.category(e.type().name()).isFriendly()), "친화 종류는 없다");
        var night = arena(true);
        var mobs = spawn(night, new WorldSpawnPolicy(), false, true, 600);
        assertFalse(mobs.isEmpty(), "몬스터는 계속 난다");
        for (Entity e : mobs) assertEquals(MobCategory.MONSTER, EntityMeta.category(e.type().name()), e.type().name());
        // spawn-monsters=false 쪽도 같은 루프: 동물만 난다
        var nm = spawn(arena(true), new WorldSpawnPolicy(), true, false, 600);
        for (Entity e : nm) assertTrue(EntityMeta.category(e.type().name()).isFriendly(), e.type().name());
    }

    private static Arena configured(boolean night, String yaml) {
        var level = arena(night);
        level.game = org.domi.furnace.server.config.game.GameTest.values(yaml);
        return level;
    }

    private static long count(List<Entity> mobs, String type) { return mobs.stream().filter(e -> e.type().name().equals(type)).count(); }

    @Test
    void gameSettingsLimitAndInterval() {
        assertTrue(spawn(configured(false, "mob-spawning: {by-category: {creature: {limit: 0}}}\n"), null, true, false, 600).isEmpty(), "limit 0");
        assertTrue(spawn(configured(false, "mob-spawning: {by-category: {creature: {interval-ticks: 0}}}\n"), null, true, false, 600).isEmpty(), "interval 0");
        assertFalse(spawn(configured(false, "mob-spawning: {enabled: false, by-category: {creature: {limit: 0}}}\n"), null, true, false, 600).isEmpty(), "꺼진 묶음은 바닐라");
        var plugin = new WorldSpawnPolicy();
        plugin.setCap(MobCategory.CREATURE, 10);
        assertFalse(spawn(configured(false, "mob-spawning: {by-category: {creature: {limit: 0}}}\n"), plugin, true, false, 600).isEmpty(), "플러그인 값이 이긴다");
    }

    @Test
    void gameSettingsPerMobChanceAndLimit() {
        var mobs = spawn(configured(true, "mob-spawning: {by-mob: {'*': {chance-percent: 0}, spider: {chance-percent: 100}}}\n"), null, false, true, 600);
        assertFalse(mobs.isEmpty(), "거미는 난다");
        // 거미 위 스켈레톤(마무리 때 태우는 기수)은 스폰 루프가 고른 것이 아니다
        for (Entity e : mobs) if (e.vehicle() == null) assertEquals("minecraft:spider", e.type().name());
        var limited = spawn(configured(true, "mob-spawning: {by-mob: {zombie: {mob-limit: 2}}}\n"), null, false, true, 900);
        assertTrue(count(limited, "minecraft:zombie") <= 2, "좀비는 2마리까지: " + count(limited, "minecraft:zombie"));
        assertTrue(limited.size() > 10, "다른 몬스터는 그대로 난다: " + limited.size());
    }

    @Test
    void gameSettingsMinimumPlayerDistance() {
        // 돌리는 청크는 플레이어에서 가장 멀어도 60칸 안이다
        assertTrue(spawn(configured(true, "mob-spawning: {min-player-distance: 100}\n"), null, false, true, 300).isEmpty());
        var level = configured(true, "mob-spawning: {min-player-distance: 4, min-spawn-point-distance: 0}\n");
        var mobs = spawn(level, null, false, true, 600);
        assertTrue(mobs.stream().anyMatch(e -> Math.hypot(e.x() - 8.5, e.z() - 8.5) < 24), "24칸 안에도 난다");
    }

    @Test
    void gameSettingsDespawnDistances() {
        var level = arena(false);
        level.player.applyMove(8.5, -60, 8.5, 0, 0, true);
        Mob z = (Mob) Entities.create(level, "minecraft:zombie");
        z.setPos(8.5 + 60, -60, 8.5);
        z.checkDespawn();
        assertFalse(z.isRemoved(), "바닐라 128");
        level.game = org.domi.furnace.server.config.game.GameTest.values("mob-despawn: {by-mob: {zombie: {hard-distance: 50}}}\n");
        Mob skeleton = (Mob) Entities.create(level, "minecraft:skeleton");
        skeleton.setPos(8.5 + 60, -60, 8.5);
        skeleton.checkDespawn();
        assertFalse(skeleton.isRemoved(), "다른 몹은 그대로");
        z.checkDespawn();
        assertTrue(z.isRemoved(), "도는 중에 바꿔도 바로 먹는다");
        level.game = org.domi.furnace.server.config.game.GameTest.values("mob-despawn: {hard-distance: -1, soft-distance: -1}\n");
        skeleton.setPos(8.5 + 500, -60, 8.5);
        for (int i = 0; i < 20000 && !skeleton.isRemoved(); i++) skeleton.checkDespawn();
        assertFalse(skeleton.isRemoved(), "-1 은 안 사라짐");
    }

    @Test
    void chunkMobLimitStopsNewMobsOnly() {
        var level = configured(true, "chunk-mob-limit: {all-mobs: 3}\n");
        spawn(level, null, false, true, 900);
        for (int cx = -2; cx <= 2; cx++) for (int cz = -2; cz <= 2; cz++) {
            long n = level.entities().inChunk(cx, cz).stream().filter(e -> e instanceof Mob && e.vehicle() == null && !e.isVehicle()).count();
            assertTrue(n <= 3, "청크 " + cx + "," + cz + ": " + n);
        }
        // 번식: 소가 둘인 청크에 same-mob 2 면 새끼가 태어나지 않고, 3 이면 태어난다
        for (int limit = 2; limit <= 3; limit++) {
            var farm = configured(false, "chunk-mob-limit: {by-mob: {cow: {same-mob: " + limit + "}}}\n");
            Animal a = (Animal) Entities.create(farm, "minecraft:cow"), b = (Animal) Entities.create(farm, "minecraft:cow");
            a.setPos(4.5, -60, 4.5);
            b.setPos(5.5, -60, 4.5);
            farm.addFreshEntity(a);
            farm.addFreshEntity(b);
            a.spawnChildFromBreeding(farm, b);
            assertEquals(limit, count(farm.entities().tickSnapshot(), "minecraft:cow"));
            // 직접 넣는 것(명령·플러그인·옮겨 온 몹)은 막지 않는다
            Entity c = Entities.create(farm, "minecraft:cow");
            c.setPos(6.5, -60, 4.5);
            assertTrue(farm.addFreshEntity(c));
        }
    }
}
