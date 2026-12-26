// 바닐라 CarvedPumpkinBlock(깎은 호박·잭오랜턴): 바라보는 방향의 반대로 놓인다. 눈·철 골렘 모양 위에 놓이면 골렘이 된다.
package org.domi.furnace.server.block.types;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockLevel;
import org.domi.furnace.server.block.BlockPatternFind;
import org.domi.furnace.server.block.Dir;
import org.domi.furnace.server.block.PlaceContext;
import org.domi.furnace.server.block.Pos;

@VanillaPort("net.minecraft.world.level.block.CarvedPumpkinBlock")
public class CarvedPumpkinBlock extends HorizontalDirectionalBlock {

    public CarvedPumpkinBlock(int block) { super(block); }

    @Override
    public void onPlace(int state, BlockLevel level, Pos pos, int oldState, boolean moved) {
        if (!B.is(oldState, B.block(state))) trySpawnGolem(level, pos);
    }

    private static final String[] SNOW_GOLEM = {"^", "#", "#"}, IRON_GOLEM = {"~^~", "###", "~#~"};

    private static boolean isPumpkin(int state) { return B.is(state, "minecraft:carved_pumpkin") || B.is(state, "minecraft:jack_o_lantern"); }

    /** 눈 골렘(호박 + 눈 블록 2), 아니면 철 골렘(T자 철 블록 + 호박, 팔 위아래는 공기) 모양을 모든 방향으로 찾아 골렘을 넣고(막히면 그대로 둔다) 블록을 지운다. */
    private static void trySpawnGolem(BlockLevel level, Pos pos) {
        BlockPatternFind.Match snow = BlockPatternFind.find(level, pos, SNOW_GOLEM, st -> B.is(st, "minecraft:snow_block"), CarvedPumpkinBlock::isPumpkin);
        if (snow != null) {
            spawn(level, false, snow.cell(0, 2), snow.cells());
            return;
        }
        BlockPatternFind.Match iron = BlockPatternFind.find(level, pos, IRON_GOLEM, st -> B.is(st, "minecraft:iron_block"), CarvedPumpkinBlock::isPumpkin);
        if (iron != null) spawn(level, true, iron.cell(1, 2), iron.cells());
    }

    private static void spawn(BlockLevel level, boolean iron, Pos at, Pos[] cells) {
        if (level.spawnGolem(iron, at, () -> clear(level, cells))) update(level, cells);
    }

    static void clear(BlockLevel level, Pos[] cells) {
        int air = B.defaultState(B.id("minecraft:air"));
        for (Pos p : cells) {
            int old = level.getBlockState(p);
            level.setBlock(p, air, 2);
            level.levelEvent(null, 2001, p, old);
        }
    }

    static void update(BlockLevel level, Pos[] cells) {
        int air = B.id("minecraft:air");
        for (Pos p : cells) level.blockUpdated(p, air);
    }

    @Override
    public int getStateForPlacement(PlaceContext ctx) { return FACING.with(defaultState(), Dir.NAME[Dir.opposite(ctx.horizontalDirection())]); }
}
