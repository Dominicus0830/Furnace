// 탄 것이나 태운 것이 있는 엔티티는 차원문에 들지 않는다(바닐라 1.20.1 NetherPortalBlock·EndPortalBlock.entityInside 의 !isPassenger && !isVehicle). 명령 /tp 의
// 다른 차원 이동(teleportTo)은 승객을 내려놓고 혼자 간다. 단일 스레드 경로(changeDimension)와, 서버 경로(moveAcross)를 같은 스레드에서 끝내는 대역 이동 둘 다 본다.
package org.domi.furnace.server.entity;

import org.domi.furnace.api.GameVersion;
import static org.junit.jupiter.api.Assertions.*;

import java.util.function.BiConsumer;
import java.util.function.Consumer;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.LevelServices;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.types.EndPortalBlock;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class PassengerPortalTest {

    @BeforeAll
    static void install() {
        org.domi.furnace.server.item.ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    private static <T extends Entity> T only(DimensionTestLevel level, Class<T> c) {
        return level.entities().tickSnapshot().stream().filter(c::isInstance).map(c::cast).filter(e -> !e.isRemoved()).findFirst().orElse(null);
    }

    /** 서버 경로 대역: 목적지를 같은 스레드에서 바로 정해 arrive 한다(없앨 수도 있다). */
    static final class SyncTravel implements LevelServices.DimensionTravel {
        final DimensionTestLevel source;
        final DimensionTestLevel target;
        boolean noDestination;
        int travels;

        SyncTravel(DimensionTestLevel source, DimensionTestLevel target) {
            this.source = source;
            this.target = target;
        }

        @Override public boolean isLevelEnabled(String dimension) { return true; }

        @Override
        public void travel(PortalTravel plan, BiConsumer<ChunkLevel, DimensionTransition> arrive) {
            travels++;
            if (noDestination) {
                arrive.accept(null, null);
                return;
            }
            arrive.accept(target, plan.complete().apply(target));
        }

        @Override public void runAtSource(int blockX, int blockZ, Consumer<ChunkLevel> task) { task.accept(source); }
    }

    private static DimensionTestLevel[] overAndEnd() {
        var over = new DimensionTestLevel(EndPortalBlock.OVERWORLD);
        var end = new DimensionTestLevel(EndPortalBlock.THE_END);
        DimensionTestLevel.link(over, end);
        over.setBlock(new Pos(2, -60, 2), B.defaultState("minecraft:end_portal"), 3);
        return new DimensionTestLevel[] {over, end};
    }

    /** 엔드 포털 칸 위 수레에 돼지를 태운다. */
    private static Pig pigInCart(DimensionTestLevel over, AbstractMinecart[] cartOut) {
        AbstractMinecart cart = AbstractMinecart.create(over, 2.5, -59.8, 2.5, AbstractMinecart.Type.RIDEABLE);
        over.addFreshEntity(cart);
        Pig pig = new Pig(over, over.nextEntityId());
        pig.setNoAi(true);
        pig.moveTo(2.5, -59.8, 2.5, 0, 0);
        over.addFreshEntity(pig);
        assertTrue(pig.startRiding(cart, true));
        cartOut[0] = cart;
        return pig;
    }

    @Test
    void cartWithPassengerStays_andEmptyCartCrosses() {
        for (boolean server : new boolean[] {false, true}) {
            var l = overAndEnd();
            var over = l[0];
            var end = l[1];
            var travel = new SyncTravel(over, end);
            if (server) over.travel = travel;
            AbstractMinecart[] c = new AbstractMinecart[1];
            Pig pig = pigInCart(over, c);
            over.tickEntities(6);
            assertFalse(c[0].isRemoved() || pig.isRemoved(), "태운 수레도 탄 돼지도 엔드 차원문에 들지 않는다");
            assertSame(c[0], pig.vehicle());
            assertEquals(0, travel.travels);
            pig.stopRiding();
            pig.moveTo(8.5, -60, 8.5, 0, 0);
            over.tickEntities(3);
            assertTrue(c[0].isRemoved(), "내리면 빈 수레는 건너간다");
            assertEquals(c[0].uuid(), only(end, AbstractMinecart.class).uuid());
            assertFalse(pig.isRemoved());
        }
    }

    @Test
    void cartWithPassengerDoesNotStartWaitingInANetherPortal() {
        var over = new DimensionTestLevel(EndPortalBlock.OVERWORLD);
        over.setBlock(new Pos(2, -60, 2), B.prop("axis").with(B.defaultState("minecraft:nether_portal"), "x"), 18);
        AbstractMinecart[] c = new AbstractMinecart[1];
        Pig pig = pigInCart(over, c);
        over.tickEntities(3);
        assertNull(c[0].portalProcess);
        assertNull(pig.portalProcess);
        pig.stopRiding();
        over.tickEntities(1);
        assertNotNull(c[0].portalProcess, "대조: 빈 수레는 든다");
    }

    @Test
    void commandTeleportToOtherDimensionLeavesPassengersBehind() {
        var l = overAndEnd();
        var over = l[0];
        var end = l[1];
        var travel = new SyncTravel(over, end);
        over.travel = travel;
        AbstractMinecart cart = AbstractMinecart.create(over, 6.5, -60, 6.5, AbstractMinecart.Type.RIDEABLE);
        over.addFreshEntity(cart);
        Pig pig = new Pig(over, over.nextEntityId());
        pig.setNoAi(true);
        pig.moveTo(6.5, -60, 6.5, 0, 0);
        over.addFreshEntity(pig);
        assertTrue(pig.startRiding(cart, true));
        assertTrue(cart.teleportToDimension(EndPortalBlock.THE_END, 0.5, -60, 0.5, 0, 0, () -> { }));
        assertNotNull(only(end, AbstractMinecart.class), "수레만 건너간다");
        assertNull(only(end, Pig.class), "바닐라 teleportTo(다른 레벨)는 unRide 만 하고 승객을 데려가지 않는다");
        assertFalse(pig.isRemoved());
        assertNull(pig.vehicle());
    }

    /** Paper: 차원문을 지나는 몹은 떠난 자리에 끈을 떨구고, 새 몹은 묶여 있지 않다. */
    @Test
    void leashDropsWhereTheMobLeft() {
        for (boolean server : new boolean[] {false, true}) {
            var l = overAndEnd();
            var over = l[0];
            var end = l[1];
            if (server) over.travel = new SyncTravel(over, end);
            var cow = new Cow(over, over.nextEntityId());
            cow.moveTo(2.5, -59.8, 2.5, 0, 0);
            over.addFreshEntity(cow);
            var knot = new LeashFenceKnotEntity(over, over.nextEntityId(), new Pos(4, -60, 4));
            over.addFreshEntity(knot);
            cow.setLeashedTo(knot, true);
            over.tickEntities(4);
            assertTrue(cow.isRemoved());
            var arrived = only(end, Cow.class);
            assertNotNull(arrived);
            assertFalse(arrived.isLeashed());
            assertFalse(arrived.saveWithoutId(new org.domi.furnace.server.net.io.nbt.NbtCompound()).contains("Leash"));
            var here = only(over, ItemEntity.class);   // 차원문 칸에 떨어져 끈도 따라 건너가기도 한다 — 어느 쪽이든 하나뿐
            var there = only(end, ItemEntity.class);
            assertTrue(here == null ^ there == null);
            assertEquals("minecraft:lead", org.domi.furnace.server.item.ItemTools.itemName((here != null ? here : there).getItem()));
        }
    }
}
