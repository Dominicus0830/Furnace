// 바닐라 CompassItem.inventoryTick: 자석석이 없어진 나침반은 target 만 잃는다.
package org.domi.furnace.server.world;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Map;
import java.util.UUID;
import org.domi.furnace.server.ConcurrentEmbeddedChannel;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.data.TagRegistries;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.item.ItemTools;
import org.domi.furnace.server.item.LodestoneCompasses;
import org.domi.furnace.server.map.MapItems;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class LodestoneCompassTest {
    private static final int SLOT = 36;
    private static final Pos STONE = new Pos(3, -50, 4);
    private static final String TRACKER = "minecraft:lodestone_tracker";

    @BeforeAll
    static void install() { ItemContext.install(new TagRegistries(org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + org.domi.furnace.api.GameVersion.RESOURCE_TAG + ".txt"))); }

    private final PoiManagerTest.Lvl level = new PoiManagerTest.Lvl();
    private final Player p = new Player(5, UUID.randomUUID(), "A", new ConcurrentEmbeddedChannel());

    private static ItemStack compass(Pos pos, String dimension, boolean tracked) {
        return ItemTools.with(new ItemStack(ItemContext.id("minecraft:item", "minecraft:compass"), 1), TRACKER,
                Map.of("target", Map.of("dimension", dimension, "pos", new int[] {pos.x(), pos.y(), pos.z()}), "tracked", tracked));
    }

    /** 플레이어 틱처럼 인벤토리를 한 번 훑고 그 칸을 돌려준다. */
    private ItemStack ticked(ItemStack s) {
        p.inventory().set(SLOT, s);
        MapItems.tick(p, () -> { throw new AssertionError("지도 없음"); }, p.dimension(), 0, (stack, slot) -> LodestoneCompasses.tick(p, slot, stack, level, null));
        return p.inventory().get(SLOT);
    }

    private static boolean hasTarget(ItemStack s) { return ItemTools.component(s, TRACKER) instanceof Map<?, ?> m && m.containsKey("target"); }

    @Test
    void keepsTargetWhileLodestoneStandsAndLosesItWhenGone() {
        level.setBlock(STONE, B.defaultState("lodestone"), 3);
        ItemStack s = compass(STONE, "minecraft:overworld", true);
        assertSame(s, ticked(s));
        level.setBlock(STONE, B.defaultState("air"), 3);
        ItemStack after = ticked(s);
        assertFalse(hasTarget(after));
        assertNotNull(ItemTools.component(after, TRACKER), "자석석 나침반 표시는 남는다");
        assertEquals(1, after.count());
    }

    @Test
    void untrackedOtherDimensionAndUnloadedChunkAreLeftAlone() {
        for (ItemStack s : new ItemStack[] {compass(STONE, "minecraft:overworld", false), compass(STONE, "minecraft:the_nether", true),
                compass(new Pos(5000, 10, 5000), "minecraft:overworld", true)}) assertSame(s, ticked(s));
    }

    @Test
    void targetOutsideWorldIsDropped() {
        assertFalse(hasTarget(ticked(compass(new Pos(0, 5000, 0), "minecraft:overworld", true))));
    }
}
