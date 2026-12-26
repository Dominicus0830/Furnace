// 물·피스톤이 블록을 부술 때(Paper BlockBreakBlockEvent): 드롭 목록이 정해진 뒤 놓기 전에 불리고, 처리기가 바꾼 목록대로 떨어진다.
package org.domi.furnace.server.block;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.plugin.GameEvents;
import org.junit.jupiter.api.Test;

class BlockBreakBlockEventTest {

    static final Pos AT = new Pos(0, -50, 0);
    static final Pos SRC = new Pos(0, -50, 1);

    static final class Lvl extends BlockPlacementTest.TestLevel {
        boolean listen, clear;
        Pos seenSource;
        final List<ItemStack> popped = new ArrayList<>();
        @Override public List<ItemStack> lootDrops(String table, int state, Pos pos, BlockActor entity, ItemStack tool, Float radius,
                                                   org.domi.furnace.server.net.io.nbt.NbtCompound be) {
            return List.of(new ItemStack(1, 1));
        }
        @Override public void popResource(Pos pos, ItemStack stack) { popped.add(stack); }
        @Override public GameEvents gameEvents() {
            return new GameEvents() {
                @Override public boolean wantsBlockBreakBlock() { return listen; }
                @Override public int blockBreakBlock(String d, Pos p, Pos source, List<ItemStack> drops, int exp) {
                    seenSource = source;
                    if (clear) drops.clear();
                    return exp;
                }
            };
        }
    }

    @Test
    void handlerSeesSourceAndCanRemoveDrops() {
        var level = new Lvl();
        int torch = B.defaultState("minecraft:torch");
        level.setBlock(AT, torch, 3);

        level.dropResourcesFromSource(torch, AT, null, SRC);
        assertEquals(1, level.popped.size());           // 처리기 없음: 평소대로 떨어진다

        level.popped.clear();
        level.listen = true;
        level.clear = true;
        level.dropResourcesFromSource(torch, AT, null, SRC);
        assertEquals(SRC, level.seenSource);
        assertTrue(level.popped.isEmpty());             // 목록에서 뺀 드롭은 떨어지지 않는다
    }
}
