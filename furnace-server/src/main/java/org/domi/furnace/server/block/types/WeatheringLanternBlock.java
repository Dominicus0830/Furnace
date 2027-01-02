// 바닐라 WeatheringLanternBlock: 구리 랜턴 — 무작위 틱 산화.
package org.domi.furnace.server.block.types;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.BlockLevel;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.RandomSource;

@VanillaPort("net.minecraft.world.level.block.WeatheringLanternBlock")
public class WeatheringLanternBlock extends LanternBlock {

    public WeatheringLanternBlock(int block) { super(block); }

    @Override
    public void randomTick(int state, BlockLevel level, Pos pos, RandomSource random) { WeatheringCopper.randomTick(state, level, pos, random); }

    @Override
    public boolean isRandomlyTicking(int state) { return WeatheringCopper.hasNext(block); }
}
