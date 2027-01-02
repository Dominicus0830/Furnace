// 바닐라 WeatheringCopperChainBlock: 구리 사슬 — 무작위 틱 산화.
package org.domi.furnace.server.block.types;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.BlockLevel;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.RandomSource;

@VanillaPort("net.minecraft.world.level.block.WeatheringCopperChainBlock")
public class WeatheringCopperChainBlock extends ChainBlock {

    public WeatheringCopperChainBlock(int block) { super(block); }

    @Override
    public void randomTick(int state, BlockLevel level, Pos pos, RandomSource random) { WeatheringCopper.randomTick(state, level, pos, random); }

    @Override
    public boolean isRandomlyTicking(int state) { return WeatheringCopper.hasNext(block); }
}
