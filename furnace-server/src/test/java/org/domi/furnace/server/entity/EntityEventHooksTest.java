// 12-22 에 더한 엔티티·플레이어 이벤트의 서버 쪽 자리: 언제 부르고, 취소하면 무엇이 그대로 남고, 바꾼 값이 어디에 쓰이는가.
// 기대값은 Paper 1.21.1 의 같은 자리(ThrownEgg.onHit·AbstractArrow.playerTouch·Villager.restock·PhantomSpawner·BaseSpawner·NaturalSpawner·Entity.setAirSupply …)에서 옮겼다.
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.plugin.GameEvents;
import org.domi.furnace.server.trade.MerchantOffer;
import org.domi.furnace.server.world.GameMode;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class EntityEventHooksTest {

    @BeforeAll
    static void install() {
        ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    static class Lvl extends DimensionTestLevel {
        Lvl() { super("minecraft:overworld"); }

        <T extends Entity> List<T> all(Class<T> type) { return getEntitiesOfClass(type, new AABB(-60, -70, -60, 60, 60, 60), e -> true); }
    }

    private static Player player() {
        var p = new Player(9, java.util.UUID.randomUUID(), "Alex", new org.domi.furnace.server.ConcurrentEmbeddedChannel());
        p.vitals().env(new PlayerVitalsTest.TestEnv());
        p.vitals().loadGameTypes(null, GameMode.SURVIVAL, false);
        p.applyMove(0.5, -60, 0.5, 0, 0, true);
        p.applyMove(0.5, -60, 0.5, 0, 0, true);
        return p;
    }

    private static <T extends Entity> T put(Lvl level, T e, double x, double z) {
        e.moveTo(x, -60, z, 0, 0);
        level.addFreshEntity(e);
        e.tracker = new EntityTracker(e, 160);
        return e;
    }

    // ------------------------------------------------------------------ 달걀

    private static Lvl breakEgg(Player thrower, GameEvents events) {
        var level = new Lvl();
        level.events = events;
        var egg = new ThrownEgg(level, level.nextEntityId());
        if (thrower != null) egg.setOwner(thrower);
        egg.moveTo(5.5, -59.9, 5.5, 0, 0);
        level.addFreshEntity(egg);
        egg.setDeltaMovement(0, -1, 0);
        for (int i = 0; i < 5 && !egg.isRemoved(); i++) egg.tick();
        assertTrue(egg.isRemoved());
        return level;
    }

    @Test
    void eggHatchesWhatTheEventSays() {
        var p = player();
        List<Object> seen = new ArrayList<>();
        var level = breakEgg(p, new GameEvents() {
            @Override public EggHatch eggHatch(Entity egg, Player thrower, EggHatch vanilla) {
                seen.add(thrower);
                return new EggHatch(true, 3, "minecraft:pig");
            }
        });
        assertEquals(List.of(p), seen);
        assertEquals(3, level.all(Pig.class).size());
        assertTrue(level.all(Pig.class).stream().allMatch(AgeableMob::isBaby), "Paper 는 부화한 것을 새끼로 만든다");
        assertTrue(level.all(Chicken.class).isEmpty());
        var none = breakEgg(null, new GameEvents() {
            @Override public EggHatch eggHatch(Entity egg, Player thrower, EggHatch vanilla) { return new EggHatch(false, 4, vanilla.type()); }
        });
        assertTrue(none.all(Chicken.class).isEmpty(), "부화하지 않게 하면 수가 있어도 태어나지 않는다");
    }

    // ------------------------------------------------------------------ 화살 줍기

    private static Arrow stuckArrow(Lvl level) {
        var a = new Arrow(level, level.nextEntityId());
        a.moveTo(3.5, -59.9, 3.5, 0, 90);
        level.addFreshEntity(a);
        a.setDeltaMovement(0, -1, 0);
        for (int i = 0; i < 12; i++) a.tick();
        a.pickup = AbstractArrow.Pickup.ALLOWED;
        return a;
    }

    private static int count(Player p, String item) {
        int n = 0;
        for (ItemStack s : p.inventory().snapshot()) if (s != null && !s.isEmpty() && item.equals(org.domi.furnace.server.item.ItemTools.itemName(s))) n += s.count();
        return n;
    }

    private static int arrows(Player p) { return count(p, "minecraft:arrow"); }

    @Test
    void cancelledArrowPickupLeavesTheArrow() {
        var level = new Lvl();
        var p = player();
        var a = stuckArrow(level);
        boolean[] allow = {false};
        ItemStack[] give = {null};
        level.events = new GameEvents() {
            @Override public boolean listensPickupArrow() { return true; }
            @Override public boolean playerPickupArrow(Player who, ItemEntity item, Entity arrow) {
                assertSame(a, arrow);
                assertEquals("minecraft:arrow", org.domi.furnace.server.item.ItemTools.itemName(item.getItem()));
                if (give[0] != null) item.setItem(give[0]);
                return allow[0];
            }
        };
        a.playerTouch(p);
        assertFalse(a.isRemoved());
        assertEquals(0, arrows(p));
        allow[0] = true;
        give[0] = B.stack("minecraft:diamond", 2);
        a.playerTouch(p);
        assertTrue(a.isRemoved());
        assertEquals(0, arrows(p), "이벤트가 바꾼 아이템이 들어간다");
        assertEquals(2, count(p, "minecraft:diamond"));
    }

    // ------------------------------------------------------------------ 주민 거래

    private static Villager farmer(Lvl level) {
        var v = new Villager(level, level.nextEntityId());
        put(level, v, 1.5, 1.5);
        v.setVillagerData("plains", "farmer", 1);
        return v;
    }

    @Test
    void cancelledTradeIsNotAddedButStillCounts() {
        var level = new Lvl();
        var v = farmer(level);
        int[] asked = {0};
        level.events = new GameEvents() {
            @Override public MerchantOffer villagerAcquireTrade(Entity merchant, MerchantOffer offer) {
                assertSame(v, merchant);
                return asked[0]++ == 0 ? null : offer;
            }
        };
        assertEquals(1, v.offers().size(), "두 거래 가운데 하나를 취소하면 하나만 남는다");
        assertEquals(2, asked[0], "취소한 거래도 수에 들어 다른 거래로 메우지 않는다");
    }

    @Test
    void cancelledReplenishKeepsTheUses() {
        var level = new Lvl();
        var v = farmer(level);
        assertEquals(2, v.offers().size());
        for (var o : v.offers()) o.increaseUses();
        var kept = v.offers().get(0);
        level.events = new GameEvents() {
            @Override public boolean villagerReplenishTrade(Entity merchant, MerchantOffer offer) { return offer != kept; }
        };
        v.restock();
        assertEquals(1, v.offers().get(0).uses());
        assertEquals(0, v.offers().get(1).uses());
    }

    // ------------------------------------------------------------------ 공기·이동

    @Test
    void airChangeCanBeCancelledOrChanged() {
        var level = new Lvl();
        var cow = put(level, new Cow(level, level.nextEntityId()), 2.5, 2.5);
        int max = cow.getAirSupply();
        int[] answer = {GameEvents.AIR_CANCELLED};
        level.events = new GameEvents() {
            @Override public boolean listensAirChange() { return true; }
            @Override public int entityAirChange(Rider who, int amount) { return answer[0]; }
        };
        cow.setAirSupply(10);
        assertEquals(max, cow.getAirSupply());
        answer[0] = 77;
        cow.setAirSupply(10);
        assertEquals(77, cow.getAirSupply());

        var p = player();
        var env = (PlayerVitalsTest.TestEnv) p.vitals().env();
        env.events = level.events;
        int before = p.vitals().air();
        answer[0] = GameEvents.AIR_CANCELLED;
        p.vitals().changeAir(5);
        assertEquals(before, p.vitals().air());
        answer[0] = 42;
        p.vitals().changeAir(5);
        assertEquals(42, p.vitals().air());
    }

    @Test
    void cancelledMovePutsTheMobBack() {
        var level = new Lvl();
        var cow = put(level, new Cow(level, level.nextEntityId()), 2.5, 2.5);
        cow.goalSelector().removeAllGoals(g -> true);
        level.tickEntities(5);
        int[] asked = {0};
        double x = cow.x();
        level.events = new GameEvents() {
            @Override public boolean listensEntityMove() { return true; }
            @Override public TeleportTarget entityMove(Entity e, double fx, double fy, double fz, float fyaw, float fpitch) {
                asked[0]++;
                assertEquals(x, fx, 1e-9);
                return new TeleportTarget("minecraft:overworld", fx, fy, fz, fyaw, fpitch);
            }
        };
        cow.setDeltaMovement(0.4, 0, 0);
        level.tickEntities(1);
        assertEquals(1, asked[0]);
        assertEquals(x, cow.x(), 1e-9, "취소하면 틱 시작의 자리");
        level.events = GameEvents.NONE;
        cow.setDeltaMovement(0.4, 0, 0);
        level.tickEntities(1);
        assertTrue(cow.x() > x + 0.1);
    }
}
