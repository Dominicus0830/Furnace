// 바닐라 1.20.1 CompassItem.inventoryTick: 자석석이 없어진 나침반은 LodestonePos 만 잃고 나머지 태그는 그대로다.
package org.domi.furnace.server.world;

import static org.junit.jupiter.api.Assertions.*;

import java.util.UUID;
import java.util.function.Consumer;
import org.domi.furnace.server.ConcurrentEmbeddedChannel;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.map.MapItems;
import org.domi.furnace.server.item.LodestoneCompasses;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.junit.jupiter.api.Test;

class LodestoneCompassTest {
    private static final int SLOT = 36;
    private static final Pos STONE = new Pos(3, -50, 4);

    private final PoiManagerTest.Lvl level = new PoiManagerTest.Lvl();
    private final Player p = new Player(5, UUID.randomUUID(), "A", new ConcurrentEmbeddedChannel());

    private static ItemStack compass(Pos pos, String dimension, Consumer<NbtCompound> more) {
        return new ItemStack(ItemContext.id("minecraft:item", "minecraft:compass"), 1).edit(t -> {
            NbtCompound at = new NbtCompound();
            at.putInt("X", pos.x());
            at.putInt("Y", pos.y());
            at.putInt("Z", pos.z());
            t.put("LodestonePos", at);
            t.putString("LodestoneDimension", dimension);
            more.accept(t);
        });
    }

    /** 플레이어 틱처럼 인벤토리를 한 번 훑고 그 칸을 돌려준다. */
    private ItemStack ticked(ItemStack s) {
        p.inventory().set(SLOT, s);
        MapItems.tick(p, () -> { throw new AssertionError("지도 없음"); }, p.dimension(), 0, (stack, slot) -> LodestoneCompasses.tick(p, slot, stack, level, null));
        return p.inventory().get(SLOT);
    }

    @Test
    void keepsPositionWhileLodestoneStands() {
        level.setBlock(STONE, B.defaultState("lodestone"), 3);
        ItemStack s = compass(STONE, "minecraft:overworld", t -> t.putBoolean("LodestoneTracked", true));
        assertSame(s, ticked(s));
    }

    @Test
    void losesOnlyPositionWhenLodestoneIsGone() {
        level.setBlock(STONE, B.defaultState("lodestone"), 3);
        level.setBlock(STONE, B.defaultState("air"), 3);
        ItemStack after = ticked(compass(STONE, "minecraft:overworld", t -> t.putBoolean("LodestoneTracked", true)));
        assertFalse(after.tag().contains("LodestonePos"));
        assertEquals("minecraft:overworld", after.tag().getString("LodestoneDimension"));
        assertTrue(after.tag().getBoolean("LodestoneTracked"));
        assertEquals(1, after.count());
    }

    @Test
    void missingTrackedFlagStillChecksButFalseDoesNot() {
        assertFalse(ticked(compass(STONE, "minecraft:overworld", t -> { })).tag().contains("LodestonePos"));
        ItemStack fixed = compass(STONE, "minecraft:overworld", t -> t.putBoolean("LodestoneTracked", false));
        assertSame(fixed, ticked(fixed));
    }

    @Test
    void otherDimensionAndUnloadedChunkAreLeftAlone() {
        ItemStack nether = compass(STONE, "minecraft:the_nether", t -> { });
        assertSame(nether, ticked(nether));
        ItemStack far = compass(new Pos(5000, 10, 5000), "minecraft:overworld", t -> { });
        assertSame(far, ticked(far));
    }

    @Test
    void positionOutsideWorldIsDropped() {
        assertFalse(ticked(compass(new Pos(0, 5000, 0), "minecraft:overworld", t -> { })).tag().contains("LodestonePos"));
    }
}
