// 끈 이벤트 EntityUnleashEvent(플레이어가 풀면 PlayerUnleashEntityEvent)·PlayerLeashEntityEvent·매듭의 HangingPlaceEvent.
// 부르는 자리·까닭·취소 규칙의 기대값은 Paper 1.21.1 의 Entity.interact·Leashable.tickLeash·Mob.startRiding·LeadItem·LeashFenceKnotEntity 에서 옮겼다.
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.api.event.entity.UnleashReason;
import org.domi.furnace.server.block.BlockPlacementTest;
import org.domi.furnace.server.block.InteractionResult;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.plugin.GameEvents;
import org.domi.furnace.server.world.GameMode;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class LeashEventTest {

    @BeforeAll
    static void install() {
        ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    static final class Lvl extends BlockPlacementTest.TestLevel {
        boolean cancelUnleash, cancelLeash, cancelKnot;
        Boolean drop;
        final List<String> log = new ArrayList<>();

        @Override public GameEvents gameEvents() {
            return new GameEvents() {
                @Override public Unleash entityUnleash(Entity e, UnleashReason reason, boolean dropLead, Player player, int hand) {
                    log.add("unleash " + reason + " " + dropLead + (player == null ? "" : " player " + hand));
                    return new Unleash(cancelUnleash, drop == null ? dropLead : drop);
                }

                @Override public boolean playerLeashEntity(Entity e, Rider holder, Player player, int hand) {
                    log.add("leash " + holder.getClass().getSimpleName() + " " + hand);
                    return !cancelLeash;
                }

                @Override public boolean leashKnotPlace(Entity knot, Player player, String dimension, Pos fence, int hand) {
                    log.add("knot " + hand);
                    return !cancelKnot;
                }
            };
        }

        List<String> took() {
            var out = List.copyOf(log);
            log.clear();
            return out;
        }

        int leads() { return getEntitiesOfClass(ItemEntity.class, new AABB(-20, -70, -20, 30, -40, 20), e -> true).size(); }
    }

    private static Player player(GameMode mode) {
        var p = new Player(9, java.util.UUID.randomUUID(), "Alex", new org.domi.furnace.server.ConcurrentEmbeddedChannel());
        p.vitals().env(new PlayerVitalsTest.TestEnv());
        p.vitals().loadGameTypes(null, mode, false);
        p.applyMove(0.5, -60, 0.5, 0, 0, true);
        p.applyMove(0.5, -60, 0.5, 0, 0, true);
        return p;
    }

    private static Cow cow(Lvl level) {
        var c = new Cow(level, level.nextEntityId());
        c.moveTo(1.5, -60, 0.5, 0, 0);
        level.addFreshEntity(c);
        return c;
    }

    private static ItemStack lead() { return new ItemStack(ItemContext.id("minecraft:item", "minecraft:lead"), 2); }

    private static LeashFenceKnotEntity knot(Lvl level, int x) {
        var k = new LeashFenceKnotEntity(level, level.nextEntityId(), new Pos(x, -60, 0));
        level.addFreshEntity(k);
        return k;
    }

    @Test
    void cancelledLeashKeepsTheLead() {
        var level = new Lvl();
        var p = player(GameMode.SURVIVAL);
        var c = cow(level);
        int slot = p.inventory().heldWindowSlot();
        p.inventory().set(slot, lead());

        level.cancelLeash = true;
        assertEquals(InteractionResult.PASS, c.interactLeash(p, 0, p.inventory().get(slot)));
        assertFalse(c.isLeashed());
        assertEquals(2, p.inventory().get(slot).count());

        level.cancelLeash = false;
        assertEquals(InteractionResult.SUCCESS, c.interactLeash(p, 0, p.inventory().get(slot)));
        assertSame(p, c.getLeashHolder());
        assertEquals(1, p.inventory().get(slot).count());
        assertEquals(List.of("leash Player 0", "leash Player 0"), level.took());
    }

    @Test
    void cancelledUnleashKeepsTheLeash() {
        var level = new Lvl();
        var p = player(GameMode.SURVIVAL);
        var c = cow(level);
        c.setLeashedTo(p, true);

        level.cancelUnleash = true;
        assertEquals(InteractionResult.FAIL, c.interactLeash(p, 1, ItemStack.EMPTY));
        assertSame(p, c.getLeashHolder());

        level.cancelUnleash = false;
        level.drop = false;   // 이벤트가 끈을 떨구지 않게 바꾼다
        assertEquals(InteractionResult.SUCCESS, c.interactLeash(p, 1, ItemStack.EMPTY));
        assertFalse(c.isLeashed());
        assertEquals(0, level.leads());
        assertEquals(List.of("unleash PLAYER_UNLEASH true player 1", "unleash PLAYER_UNLEASH true player 1"), level.took());
    }

    @Test
    void tooFarCanBeCancelledButGoneHolderCannot() {
        var level = new Lvl();
        level.cancelUnleash = true;
        for (Cow e : List.of(cow(level), cow(level))) {
            var far = knot(level, 13);
            e.setLeashedTo(far, false);
            e.leashTick();
            assertTrue(e.isLeashed(), "취소하면 멀어도 안 끊긴다");
            assertEquals(List.of("unleash DISTANCE true"), level.took());
            int before = level.leads();
            far.discard();
            e.leashTick();
            assertFalse(e.isLeashed(), "붙잡은 쪽이 없어지면 취소해도 풀린다");
            assertEquals(List.of("unleash HOLDER_GONE true"), level.took());
            assertEquals(before + 1, level.leads());
        }
    }

    @Test
    void sittingPetTooFarCanBeCancelled() {
        var level = new Lvl();
        level.cancelUnleash = true;
        var w = new Wolf(level, level.nextEntityId());
        w.moveTo(0.5, -60, 0.5, 0, 0);
        level.addFreshEntity(w);
        w.setInSittingPose(true);
        w.setLeashedTo(knot(level, 13), false);
        w.leashTick();
        assertTrue(w.isLeashed());
        level.cancelUnleash = false;
        w.leashTick();
        assertFalse(w.isLeashed());
        assertEquals(List.of("unleash DISTANCE true", "unleash DISTANCE true"), level.took());
    }

    @Test
    void ridingUnleashesUnlessCancelled() {
        var level = new Lvl();
        var c = cow(level);
        var b = new Boat(level, level.nextEntityId());
        b.moveTo(0.5, -59.625, 0.5, 0, 0);
        level.addFreshEntity(b);
        c.setLeashedTo(knot(level, 2), false);
        level.cancelUnleash = true;
        assertTrue(c.startRiding(b, true));
        assertTrue(c.isLeashed());
        c.stopRiding();
        level.cancelUnleash = false;
        assertTrue(c.startRiding(b, true));
        assertFalse(c.isLeashed());
        assertEquals(List.of("unleash UNKNOWN true", "unleash UNKNOWN true"), level.took());
    }

    @Test
    void bindingToAFenceAsksForTheKnotThenEachMob() {
        var level = new Lvl();
        var p = player(GameMode.SURVIVAL);
        var c = cow(level);
        var pos = new Pos(2, -60, 0);
        c.setLeashedTo(p, true);

        level.cancelKnot = true;
        assertFalse(LeashFenceKnotEntity.bindPlayerMobs(p, level, pos, 0));
        assertSame(p, c.getLeashHolder());
        assertEquals(0, knots(level));
        assertEquals(List.of("knot 0"), level.took());

        level.cancelKnot = false;
        level.cancelLeash = true;
        assertFalse(LeashFenceKnotEntity.bindPlayerMobs(p, level, pos, 0));
        assertSame(p, c.getLeashHolder());
        assertEquals(0, knots(level), "하나도 안 묶였으면 매듭을 없앤다");
        assertEquals(List.of("knot 0", "leash LeashFenceKnotEntity 0"), level.took());

        level.cancelLeash = false;
        assertTrue(LeashFenceKnotEntity.bindPlayerMobs(p, level, pos, 1));
        assertInstanceOf(LeashFenceKnotEntity.class, c.getLeashHolder());
        assertEquals(List.of("knot 1", "leash LeashFenceKnotEntity 1"), level.took());
    }

    private static int knots(Lvl level) {
        return level.getEntitiesOfClass(LeashFenceKnotEntity.class, new AABB(-20, -70, -20, 30, -40, 20), k -> !k.isRemoved()).size();
    }

    @Test
    void clickingTheKnotFreesEveryMobUnlessCancelled() {
        for (GameMode mode : new GameMode[]{GameMode.SURVIVAL, GameMode.CREATIVE}) {
            var level = new Lvl();
            var p = player(mode);
            var k = knot(level, 2);
            var c = cow(level);
            c.setLeashedTo(k, true);
            boolean drop = mode == GameMode.SURVIVAL;

            level.cancelUnleash = true;
            k.interact(p, 0);
            assertTrue(c.isLeashed());
            assertFalse(k.isRemoved(), "하나라도 취소하면 매듭이 남는다");

            level.cancelUnleash = false;
            k.interact(p, 0);
            assertFalse(c.isLeashed());
            assertTrue(k.isRemoved());
            assertEquals(drop ? 1 : 0, level.leads());
            String line = "unleash PLAYER_UNLEASH " + drop + " player 0";
            assertEquals(List.of(line, line), level.took());
        }
    }

    /** Paper 1.20.1: 취소된 몹은 맨 것으로 치지 않아, 맨 것도 풀 것도 없는 매듭은 없어진다. */
    @Test
    void cancelledMoveToTheKnotRemovesTheEmptyKnot() {
        var level = new Lvl();
        var p = player(GameMode.SURVIVAL);
        var k = knot(level, 2);
        var c = cow(level);
        c.setLeashedTo(p, true);
        level.cancelLeash = true;
        k.interact(p, 0);
        assertSame(p, c.getLeashHolder());
        assertTrue(k.isRemoved());
        k = knot(level, 2);
        level.cancelLeash = false;
        k.interact(p, 0);
        assertSame(k, c.getLeashHolder());
        assertEquals(List.of("leash LeashFenceKnotEntity 0", "leash LeashFenceKnotEntity 0"), level.took());
    }
}
