// 12-23 빠졌던 이벤트 둘째 묶음: 허기 소모·조합법 배우기·열매 따기·몹 담기·습격의 서버 쪽 자리.
// 기대값은 Paper 1.21.1 의 같은 자리(Player.causeFoodExhaustion, ServerRecipeBook.addRecipes, SweetBerryBushBlock.useWithoutItem, Bucketable.bucketMobPickup, Raid.tick …)에서 옮겼다.
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.api.event.player.PlayerExhaustionEvent;
import org.domi.furnace.api.event.world.RaidStopEvent;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BreakerActor;
import org.domi.furnace.server.block.InteractionResult;
import org.domi.furnace.server.block.LevelServices;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.effect.MobEffect;
import org.domi.furnace.server.effect.MobEffectInstance;
import org.domi.furnace.server.entity.damage.DamageType;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.item.ItemTools;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.plugin.GameEvents;
import org.domi.furnace.server.recipe.TestRecipes;
import org.domi.furnace.server.world.GameMode;
import org.domi.furnace.server.world.raid.Raid;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class PlayerRaidEventHooksTest {

    @BeforeAll
    static void install() {
        ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    private static Player player(GameEvents events) {
        var p = EntityEventHooksTest.player();
        var env = new PlayerVitalsTest.TestEnv();
        env.events = events;
        p.vitals().env(env);
        return p;
    }

    private static ItemStack item(String name) { return new ItemStack(ItemContext.id("minecraft:item", name), 1); }

    // ------------------------------------------------------------------ 허기

    /** 거리에 곱한 값이라 0.099999994 처럼 나온다 — 소수 둘째 자리로 맞춘다. */
    private static String rounded(String line) {
        int at = line.lastIndexOf(' ');
        return line.substring(0, at + 1) + Math.round(Float.parseFloat(line.substring(at + 1)) * 100) / 100.0;
    }

    @Test
    void exhaustionTellsTheReasonAndUsesWhatTheEventSays() {
        List<String> log = new ArrayList<>();
        float[] answer = {-1};   // 음수면 그대로
        var p = player(new GameEvents() {
            @Override
            public float exhaustion(Player who, PlayerExhaustionEvent.Reason reason, float amount) {
                log.add(reason + " " + amount);
                return answer[0] < 0 ? amount : answer[0];
            }
        });
        var v = p.vitals();
        v.onMove(0, 0.42, 0, true, false, false, false, false, false, null, null, false);
        v.onMove(0, 0.42, 0, true, false, true, false, false, false, null, null, false);
        v.onMove(1, 0, 0, true, true, true, false, false, false, null, null, false);
        v.onMove(1, 0, 0, true, true, false, false, false, false, null, null, false);
        v.onMove(1, 0, 0, true, true, false, false, true, false, null, null, false);
        v.onMove(1, 0, 0, true, true, false, false, true, true, null, null, false);
        assertEquals(List.of("JUMP 0.05", "JUMP_SPRINT 0.2", "SPRINT 0.1", "WALK 0.0", "WALK_ON_WATER 0.01", "WALK_UNDERWATER 0.01"),
                log.stream().map(PlayerRaidEventHooksTest::rounded).toList());
        for (int i = 0; i < 60; i++) v.tick(PlayerVitalsTest.DRY);   // 접속 무적 지나기
        log.clear();
        v.hurt(DamageType.byKey("minecraft:cactus"), 1.0F);
        v.causeFoodExhaustion(0.5F);
        new BreakerActor(p, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, 0, false, 36).causeFoodExhaustion(0.005F);
        assertEquals(List.of("DAMAGED 0.1", "UNKNOWN 0.5", "BLOCK_MINED 0.005"), log);

        float before = v.exhaustion();
        answer[0] = 2.0F;
        v.causeFoodExhaustion(0.5F);
        assertEquals(before + 2.0F, v.exhaustion(), 1e-5);
        answer[0] = Float.NaN;
        v.causeFoodExhaustion(0.5F);
        assertEquals(before + 2.0F, v.exhaustion(), 1e-5, "취소하면 쌓이지 않는다");

        log.clear();
        v.setGameMode(GameMode.CREATIVE);
        v.causeFoodExhaustion(0.5F);
        assertEquals(List.of(), log, "무적 능력이면 묻지 않는다");
    }

    // ------------------------------------------------------------------ 조합법

    @Test
    void refusedRecipeIsNotLearnedAndKnownOnesAreNotAsked() throws Exception {
        var recipes = TestRecipes.manager();
        Assumptions.assumeTrue(recipes != null, "로컬 바닐라 데이터 없음");
        List<String> asked = new ArrayList<>();
        var p = player(new GameEvents() {
            @Override
            public boolean recipeDiscover(Player who, String recipe) {
                asked.add(recipe);
                return !recipe.equals("minecraft:stick");
            }
        });
        var ids = List.of(ResourceId.parse("minecraft:stick"), ResourceId.parse("minecraft:crafting_table"));
        assertEquals(1, p.awardRecipes(ids, recipes));
        assertEquals(List.of(ResourceId.parse("minecraft:crafting_table")), p.recipeBook().knownRecipes());
        p.awardRecipes(ids, recipes);
        assertEquals(List.of("minecraft:stick", "minecraft:crafting_table", "minecraft:stick"), asked);
    }

    // ------------------------------------------------------------------ 열매

    @Test
    void harvestDropsWhatTheEventLeavesAndCancelKeepsTheBerries() {
        int bush = B.prop("age").withInt(B.defaultState("minecraft:sweet_berry_bush"), 3), vines = B.prop("berries").with(B.defaultState("minecraft:cave_vines"), true);
        for (int full : new int[] {bush, vines}) {
            var level = new EntityEventHooksTest.Lvl();
            var pos = new Pos(2, -60, 2);
            boolean[] cancel = {true};
            List<String> seen = new ArrayList<>();
            level.events = new GameEvents() {
                @Override
                public List<ItemStack> harvestBlock(Player who, String dimension, Pos at, int state, List<ItemStack> drops) {
                    assertEquals(pos, at);
                    assertEquals(full, state);
                    for (var s : drops) seen.add(ItemTools.itemName(s));
                    return cancel[0] ? null : List.of(item("diamond"));
                }
            };
            level.setBlock(pos, full, 2);
            var actor = new BreakerActor(player(level.events), ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, 0, false, 36);
            assertEquals(InteractionResult.SUCCESS, B.behavior(full).useWithoutItem(full, level, pos, actor, null));
            assertEquals(full, level.getBlockState(pos), "취소하면 열매가 남는다");
            assertTrue(level.all(ItemEntity.class).isEmpty());
            cancel[0] = false;
            assertEquals(InteractionResult.CONSUME, B.behavior(full).useWithoutItem(full, level, pos, actor, null));
            assertNotEquals(full, level.getBlockState(pos));
            assertEquals(List.of("minecraft:diamond"), level.all(ItemEntity.class).stream().map(e -> ItemTools.itemName(e.getItem())).toList());
            assertEquals(1, new java.util.HashSet<>(seen).size(), seen.toString());
        }
    }

    // ------------------------------------------------------------------ 양동이

    @Test
    void bucketEventChoosesTheBucketAndCancelLeavesTheFish() {
        var level = new EntityEventHooksTest.Lvl();
        ItemStack[] answer = {null};
        level.events = new GameEvents() {
            @Override
            public ItemStack bucketEntity(Player who, Entity mob, ItemStack held, ItemStack filled, int hand) {
                assertEquals("minecraft:water_bucket", ItemTools.itemName(held));
                assertEquals("minecraft:cod_bucket", ItemTools.itemName(filled));
                return answer[0];
            }
        };
        var p = player(level.events);
        int slot = p.inventory().heldWindowSlot();
        p.inventory().set(slot, item("water_bucket"));
        var cod = EntityEventHooksTest.put(level, new Cod(level, level.nextEntityId()), 0.5, 0.5);
        assertTrue(cod.interact(p, 0, p.inventory().get(slot), null));
        assertFalse(cod.isRemoved());
        assertEquals("minecraft:water_bucket", ItemTools.itemName(p.inventory().get(slot)));
        answer[0] = item("lava_bucket");
        assertTrue(cod.interact(p, 0, p.inventory().get(slot), null));
        assertTrue(cod.isRemoved());
        assertEquals("minecraft:lava_bucket", ItemTools.itemName(p.inventory().get(slot)));
    }

    // ------------------------------------------------------------------ 습격

    /** 습격 이벤트를 적는 레벨: 난이도와 마을인지를 바꿀 수 있다. */
    private static final class RaidLvl extends PatrolSpawnerTest.PatrolLevel {
        final List<String> log = new ArrayList<>();
        int difficulty = 2;
        boolean village = true, allow = true;
        Player player;
        Raider leader;
        List<? extends Entity> wave = List.of();
        final GameEvents events = new GameEvents() {
            @Override
            public boolean raidTrigger(Raid raid, Player who) {
                log.add("trigger " + raid.raidOmenLevel());
                return allow;
            }

            @Override
            public void raidSpawnWave(Raid raid, Entity boss, List<? extends Entity> raiders) {
                log.add("wave " + raid.groupsSpawned());
                leader = (Raider) boss;
                wave = List.copyOf(raiders);
            }

            @Override public void raidFinish(Raid raid, List<Player> winners) { log.add("finish " + raid.status() + " " + winners.size()); }

            @Override
            public void raidStop(Raid raid, RaidStopEvent.Reason reason) {
                assertFalse(raid.isStopped(), "멈추기 직전에 부른다");
                log.add("stop " + reason);
            }
        };

        RaidLvl() { super(11L); }

        @Override
        protected LevelServices services() {
            return new LevelServices.Delegating(super.services()) {
                @Override public int difficulty() { return difficulty; }
                @Override public GameEvents gameEvents() { return events; }
                @Override public void forEachPlayer(Consumer<Player> c) { if (player != null) c.accept(player); }
            };
        }

        @Override public GameEvents gameEvents() { return events; }

        @Override public boolean isVillage(Pos pos) { return village && Math.abs(pos.x() - 8) < 24 && Math.abs(pos.z() - 8) < 24; }
    }

    private static Raid raid(RaidLvl level, String status, int spawned, long active, int post) {
        var t = new NbtCompound();
        t.putInt("Id", 3);
        t.putBoolean("Started", true);
        t.putBoolean("Active", true);
        t.putLong("TicksActive", active);
        t.putInt("GroupsSpawned", spawned);
        t.putInt("PreRaidTicks", 1);
        t.putInt("PostRaidTicks", post);
        t.putInt("NumGroups", 5);
        t.putString("Status", status);
        t.putInt("CX", 8);
        t.putInt("CY", -60);
        t.putInt("CZ", 8);
        return new Raid(level, t);
    }

    @Test
    void raidTriggerCancelTakesTheOmenAndStartsNothing() {
        var level = new RaidLvl();
        var p = level.player = player(level.events);
        var pos = new Pos(8, -60, 8);
        p.vitals().addEffect(new MobEffectInstance(MobEffect.RAID_OMEN, 600, 1));
        level.allow = false;
        assertNull(level.raids().createOrExtendRaid(p, pos));
        assertTrue(level.raids().all().isEmpty());
        assertNull(p.vitals().getEffect(MobEffect.RAID_OMEN), "Paper 는 막힌 습격 징조를 지운다");

        p.vitals().addEffect(new MobEffectInstance(MobEffect.RAID_OMEN, 600, 1));
        level.allow = true;
        var raid = level.raids().createOrExtendRaid(p, pos);
        assertSame(raid, level.raids().get(raid.id()));
        assertEquals(2, raid.raidOmenLevel());
        assertEquals(List.of("trigger 0", "trigger 0"), level.log, "단계를 더하기 전에 묻는다");
    }

    @Test
    void waveEventCarriesTheLeaderAndEveryRaider() {
        var level = new RaidLvl();
        var raid = raid(level, "ongoing", 0, 0, 0);
        for (int i = 0; i < 40 && level.log.isEmpty(); i++) raid.tick();
        assertEquals(List.of("wave 1"), level.log);
        assertEquals(raid.getTotalRaidersAlive(), level.wave.size());
        assertTrue(level.wave.contains(level.leader));
        assertSame(level.leader, raid.getLeader(1));
    }

    @Test
    void everyStopSaysWhy() {
        var level = new RaidLvl();
        level.difficulty = 0;
        raid(level, "ongoing", 1, 0, 0).tick();
        level.difficulty = 2;
        raid(level, "ongoing", 1, 47999, 0).tick();
        level.village = false;
        raid(level, "ongoing", 0, 0, 0).tick();
        assertEquals(List.of("stop PEACE", "stop TIMEOUT", "stop NOT_IN_VILLAGE", "wave 1"), level.log,
                "바닐라는 마을을 잃어 멈춘 틱에도 끝까지 돌아 첫 무리를 부른다");

        level.log.clear();
        var lost = raid(level, "ongoing", 5, 0, 0);
        lost.tick();
        assertTrue(lost.isLoss());
        assertEquals(List.of("finish LOSS 0"), level.log, "진 습격은 멈춤이 아니라 끝남");
        for (int i = 0; i < 600; i++) lost.tick();
        assertEquals(List.of("finish LOSS 0", "stop FINISHED"), level.log);
        assertTrue(lost.isStopped());
    }

    @Test
    void victoryNamesTheHeroes() {
        var level = new RaidLvl();
        var p = level.player = player(level.events);
        var raid = raid(level, "ongoing", 5, 0, 40);
        raid.addHeroOfTheVillage(p);
        raid.tick();
        assertTrue(raid.isVictory());
        assertEquals(List.of("finish VICTORY 1"), level.log);
        assertNotNull(p.vitals().getEffect(MobEffect.HERO_OF_THE_VILLAGE));
    }
}
