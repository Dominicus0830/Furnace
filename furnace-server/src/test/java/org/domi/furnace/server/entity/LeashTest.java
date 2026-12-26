// 가죽끈(Mob.tickLeash): 거리별 동작(6칸 초과 당김, 10칸 초과 끊김), NBT 저장/복원, set_entity_link 직렬화.
// 기대값은 바닐라 1.20.1 디컴파일(PathfinderMob.tickLeash, Mob.tickLeash·restoreLeashFromSave)을 손으로 계산했다.
package org.domi.furnace.server.entity;

import org.domi.furnace.server.net.protocol.PacketIds;
import org.domi.furnace.api.GameVersion;
import static org.junit.jupiter.api.Assertions.*;

import io.netty.buffer.Unpooled;
import org.domi.furnace.server.block.BlockPlacementTest;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.protocol.play.SetEntityLink;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class LeashTest {

    @BeforeAll
    static void install() {
        org.domi.furnace.server.item.ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    /** 매듭은 (kx+0.5, -59.625, 0.5) 에 놓인다(칸 위 0.375). 소는 같은 높이 x=0.5. */
    private static LeashFenceKnotEntity knot(BlockPlacementTest.TestLevel level, int kx) {
        var k = new LeashFenceKnotEntity(level, level.nextEntityId(), new Pos(kx, -60, 0));
        level.addFreshEntity(k);
        return k;
    }

    private static Cow cow(BlockPlacementTest.TestLevel level) {
        Cow c = new Cow(level, level.nextEntityId());
        c.moveTo(0.5, -59.625, 0.5, 0, 0);
        level.addFreshEntity(c);
        return c;
    }

    @Test
    void elasticPullBeyondSixBlocks() {
        var level = new BlockPlacementTest.TestLevel();
        var k = knot(level, 8);          // 거리 정확히 8.0
        Cow c = cow(level);
        c.setLeashedTo(k, false);
        c.leashTick();
        // dx = (8.5-0.5)/8 = 1.0 → copySign(1*1*0.4, 1) = 0.4, dy=dz=0
        assertEquals(0.4, c.vx(), 1e-12);
        assertTrue(c.isLeashed());
    }

    @Test
    void closeRangeDoesNotPull() {
        var level = new BlockPlacementTest.TestLevel();
        var k = knot(level, 5);          // 거리 5.0 (6 이하)
        Cow c = cow(level);
        c.setLeashedTo(k, false);
        c.leashTick();
        assertEquals(0.0, c.vx(), 1e-12);
        assertTrue(c.isLeashed());
        // PathfinderMob.tickLeash: 붙잡은 쪽 칸 둘레 5칸으로 제한
        assertTrue(c.hasRestriction());
        assertEquals(5.0F, c.getRestrictRadius());
    }

    /** Paper pluginRemoved: 플러그인이 지운 엔티티에 맨 끈은 저장되지 않고, 끊길 때 끈 아이템도 안 떨어진다. */
    @Test
    void holderRemovedByPluginDropsNoLead() {
        for (boolean plugin : new boolean[] {true, false}) {
            var level = new BlockPlacementTest.TestLevel();
            Cow c = cow(level);
            Cow holder = new Cow(level, level.nextEntityId());
            holder.moveTo(2.5, -59.625, 0.5, 0, 0);
            level.addFreshEntity(holder);
            c.setLeashedTo(holder, false);
            c.leashTick();
            holder.pluginRemoved = plugin;
            var tag = new NbtCompound();
            c.addAdditionalSaveData(tag);
            assertEquals(!plugin, tag.contains("Leash"));
            holder.discard();
            c.leashTick();
            assertFalse(c.isLeashed());
            assertEquals(plugin ? 0 : 1, level.getEntitiesOfClass(ItemEntity.class, c.boundingBox().inflate(4, 4, 4), e -> true).size());
        }
    }

    @Test
    void breaksBeyondTenBlocksAndDropsLead() {
        var level = new BlockPlacementTest.TestLevel();
        var k = knot(level, 11);         // 거리 11.0 (> 10)
        Cow c = cow(level);
        c.setLeashedTo(k, false);
        c.leashTick();
        assertFalse(c.isLeashed());
        assertNull(c.leashPending());
        assertTrue(c.hasRestriction());   // 1.20.1: 끊겨도 제한 구역은 남는다
        var items = level.getEntitiesOfClass(ItemEntity.class, c.boundingBox().inflate(2, 2, 2), e -> true);
        assertEquals(1, items.size());
    }

    @Test
    void holderRemovedDropsLead() {
        var level = new BlockPlacementTest.TestLevel();
        var k = knot(level, 3);
        Cow c = cow(level);
        c.setLeashedTo(k, false);
        k.discard();
        c.leashTick();
        assertFalse(c.isLeashed());
    }

    @Test
    void enemyCannotBeLeashed() {
        var level = new BlockPlacementTest.TestLevel();
        assertTrue(cow(level).canBeLeashed());
        assertFalse(new Zombie(level, level.nextEntityId()).canBeLeashed());
    }

    @Test
    void saveKnotAsBlockPosAndEntityAsUuid() {
        var level = new BlockPlacementTest.TestLevel();
        var k = knot(level, 4);
        Cow c = cow(level);
        c.setLeashedTo(k, false);
        NbtCompound t = c.save();
        NbtCompound kt = (NbtCompound) t.tags().get("Leash");
        assertEquals(4, kt.getInt("X"));
        assertEquals(-60, kt.getInt("Y"));
        assertEquals(0, kt.getInt("Z"));
        Cow d = cow(level);
        d.setLeashedTo(c, false);   // 소를 붙잡은 쪽으로(UUID 저장 경로)
        NbtCompound u = (NbtCompound) d.save().tags().get("Leash");
        assertArrayEquals(Entity.uuidToInts(c.uuid()), (int[]) u.tags().get("UUID"));
    }

    @Test
    void restoreFromUuidAndKnotPos() {
        var level = new BlockPlacementTest.TestLevel();
        var k = knot(level, 4);
        Cow a = cow(level);
        NbtCompound tag = a.save();
        NbtCompound leash = new NbtCompound();
        leash.putIntArray("UUID", Entity.uuidToInts(k.uuid()));
        tag.putCompound("Leash", leash);
        Cow b = (Cow) Entities.load(level, tag);
        b.setUuid(java.util.UUID.randomUUID());
        assertNotNull(b.leashPending());
        assertFalse(b.isLeashed());     // 아직 못 이었다
        level.addFreshEntity(b);
        b.leashTick();
        assertSame(k, b.getLeashHolder());

        // 울타리 좌표로 저장된 끈: 그 칸의 매듭을 찾거나 만든다
        NbtCompound t2 = a.save();
        NbtCompound at = new NbtCompound();
        at.putInt("X", 4);
        at.putInt("Y", -60);
        at.putInt("Z", 0);
        t2.putCompound("Leash", at);
        Cow e = (Cow) Entities.load(level, t2);
        e.setUuid(java.util.UUID.randomUUID());
        level.addFreshEntity(e);
        e.leashTick();
        assertSame(k, e.getLeashHolder());
    }

    @Test
    void pendingLeashSurvivesRoundTripAndDropsAfter100Ticks() {
        var level = new BlockPlacementTest.TestLevel();
        Cow a = cow(level);
        NbtCompound tag = a.save();
        NbtCompound leash = new NbtCompound();
        leash.putIntArray("UUID", new int[]{5, 6, 7, 8});
        tag.putCompound("Leash", leash);
        Cow b = (Cow) Entities.load(level, tag);
        assertArrayEquals(new int[]{5, 6, 7, 8}, (int[]) ((NbtCompound) b.save().tags().get("Leash")).tags().get("UUID"));
        b.tickCount = 101;
        b.leashTick();   // 붙잡은 쪽이 없고 tickCount > 100: 끈 아이템을 떨구고 끈 정보를 지운다
        assertNull(b.leashPending());
    }

    @Test
    void setEntityLinkWritesTwoInts() {
        var buf = Unpooled.buffer();
        new SetEntityLink(5, 0).write(buf);
        byte[] b = new byte[buf.readableBytes()];
        buf.readBytes(b);
        assertArrayEquals(new byte[]{0, 0, 0, 5, 0, 0, 0, 0}, b);
        assertEquals(PacketIds.PLAY_CLIENTBOUND_SET_ENTITY_LINK, SetEntityLink.ID);
    }
}
