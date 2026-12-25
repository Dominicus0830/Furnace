// Paper DamageSource 덧붙임이 피해 이벤트까지 오는지: 블록 피해의 블록 칸(선인장·마그마·모닥불·석순), 휩쓸기 표시,
// 그리고 공격 쿨다운 초기화가 Player.attack 이 아니라 피해가 들어갈 때(PlayerAttackEntityCooldownResetEvent) 일어나는지.
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockPlacementTest;
import org.domi.furnace.server.block.Blocks;
import org.domi.furnace.server.block.LevelServices;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.entity.damage.DamageContext;
import org.domi.furnace.server.entity.damage.ServerDamagePreview;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.ConcurrentEmbeddedChannel;
import org.domi.furnace.server.plugin.GameEvents;
import org.domi.furnace.server.world.GameMode;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class PaperDamageSourceTest {

    @BeforeAll
    static void install() {
        ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
        ItemContext.installTags(org.domi.furnace.server.net.registry.TagSet.load("registries/tags-" + GameVersion.RESOURCE_TAG + ".txt"));   // 쓸기는 #swords 만
    }

    /** 피해 이벤트가 만들어질 때 건 덧붙임을 모은다(PluginGameEvents 처럼 take). */
    private static final class Seen extends ArrayList<DamageContext.Extras> {
        final List<String> causes = new ArrayList<>();
    }

    private static final class EventLevel extends BlockPlacementTest.TestLevel {
        final Seen seen = new Seen();
        final GameEvents events = new GameEvents() {
            @Override public boolean wantsEntityDamage() { return true; }

            @Override
            public boolean entityDamage(LivingEntity e, String cause, Rider causing, Rider direct, ServerDamagePreview preview, double[] m) {
                seen.add(DamageContext.take());
                seen.causes.add(cause);
                return true;
            }
        };

        @Override
        protected LevelServices services() {
            return new LevelServices.Delegating(LevelServices.DEFAULT) {
                @Override public GameEvents gameEvents() { return events; }
            };
        }
    }

    private static Zombie zombie(EventLevel level) {
        var z = new Zombie(level, level.nextEntityId());
        z.moveTo(0.5, -60, 0.5, 0, 0);
        return z;
    }

    @Test
    void blockDamageCarriesTheBlockPosition() {
        var level = new EventLevel();
        var z = zombie(level);
        Pos cactus = new Pos(0, -60, 0);
        int s = Blocks.get().defaultState("minecraft:cactus");
        B.behavior(s).entityInside(s, level, cactus, z);
        z.invulnerableTime = 0;
        Pos magma = new Pos(0, -61, 0);
        int mg = Blocks.get().defaultState("minecraft:magma_block");
        B.behavior(mg).stepOn(level, magma, mg, z);
        z.invulnerableTime = 0;
        Pos fire = new Pos(3, -60, 3);
        int cf = Blocks.get().defaultState("minecraft:campfire");
        B.behavior(cf).entityInside(cf, level, fire, z);
        assertEquals(List.of("cactus", "hot_floor", "campfire"), level.seen.causes, "모닥불은 몹에게도 campfire 피해(바닐라·Paper)");
        assertEquals(cactus, level.seen.get(0).block());
        assertEquals(magma, level.seen.get(1).block());
        assertEquals(fire, level.seen.get(2).block());
        z.invulnerableTime = 0;
        z.hurt(Entity.Damage.CACTUS, 1.0F);
        assertNull(level.seen.get(3), "덧붙임은 그 피해 하나에만(끝나면 비운다)");
    }

    @Test
    void stalagmiteFallCarriesTheBlock() {
        var level = new EventLevel();
        var z = zombie(level);
        z.fallDistance = 10.0F;
        Pos tip = new Pos(0, -61, 0);
        int s = Blocks.get().defaultState("minecraft:pointed_dripstone");   // 기본 = 위를 향한 끝(석순)
        B.behavior(s).fallOn(level, s, tip, z, 10.0F);
        assertEquals(List.of("stalagmite"), level.seen.causes);
        assertEquals(tip, level.seen.get(0).block());
    }

    // ------------------------------------------------------------------ 플레이어 근접

    private static final PlayerVitals.Surroundings DRY = new PlayerVitals.Surroundings(true, false, false, false, null, false, -64);

    private static ItemStack item(String name) { return new ItemStack(ItemContext.id("minecraft:item", name), 1, null); }

    private static Player player(int id, double x, float yaw, PlayerVitalsTest.TestEnv env) {
        var p = new Player(id, UUID.randomUUID(), "P" + id, new ConcurrentEmbeddedChannel());
        p.vitals().env(env);
        p.vitals().loadGameTypes(null, GameMode.SURVIVAL, false);
        p.applyMove(x, -60, 0.5, yaw, 0, true);
        p.applyMove(x, -60, 0.5, yaw, 0, true);
        for (int i = 0; i < 100; i++) p.vitals().tick(DRY);
        return p;
    }

    private static PlayerMelee.World world(ZombieCombatTest.ArenaLevel level, Player... ps) {
        return new PlayerMelee.World() {
            public org.domi.furnace.server.block.ChunkLevel level() { return level; }
            public Iterable<Player> players() { return List.of(ps); }
        };
    }

    @Test
    void cooldownResetEventCancelKeepsTheCooldown() {
        var env = new PlayerVitalsTest.TestEnv();
        List<Float> strengths = new ArrayList<>();
        boolean[] allow = {false};
        env.events = new GameEvents() {
            @Override
            public boolean attackCooldownReset(Player attacker, Rider victim, float strength) {
                strengths.add(strength);
                return allow[0];
            }
        };
        var level = new ZombieCombatTest.ArenaLevel();
        var a = player(1, 0.5, -90, env);
        var v = player(2, 1.5, 90, env);
        a.tickAttackStrength();
        a.attackStrengthTicker = 100;
        assertTrue(PlayerMelee.attack(world(level, a, v), a, v).hurt());
        assertEquals(List.of(1.0F), strengths, "Paper: 피해가 들어갈 때(actuallyHurt) 한 번, 초기화 직전 힘");
        assertEquals(100, a.attackStrengthTicker, "취소하면 Player.attack 도 초기화하지 않는다");
        allow[0] = true;
        var w = player(3, 1.5, 90, env);
        assertTrue(PlayerMelee.attack(world(level, a, w), a, w).hurt());
        assertEquals(0, a.attackStrengthTicker);
    }

    @Test
    void sweepVictimsGetTheSweepFlag() {
        var env = new PlayerVitalsTest.TestEnv();
        List<DamageContext.Extras> seen = new ArrayList<>();
        env.events = new GameEvents() {
            @Override public boolean wantsEntityDamage() { return true; }

            @Override
            public boolean playerDamage(Player pl, String cause, Rider causing, Rider direct, ServerDamagePreview preview, double[] m) {
                seen.add(DamageContext.take());
                return true;
            }
        };
        var level = new ZombieCombatTest.ArenaLevel();
        var a = player(1, 0.5, -90, env);
        var v = player(2, 1.5, 90, env);
        var o = player(3, 2.3, 90, env);
        a.inventory().set(a.inventory().heldWindowSlot(), item("minecraft:diamond_sword"));
        a.tickAttackStrength();
        a.attackStrengthTicker = 100;
        PlayerMelee.attack(world(level, a, v, o), a, v);
        assertEquals(2, seen.size());
        assertNull(seen.get(0), "주 대상은 휩쓸기 아님(치명타도 아님)");
        assertTrue(seen.get(1).has(DamageContext.SWEEP));
        assertEquals(19.0F, o.vitals().health(), 1e-4);
    }
}
