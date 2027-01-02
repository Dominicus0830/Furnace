// 바닐라 WeatheringCopperChestBlock: 녹스는 구리 상자. 오른쪽이 아니고 아무도 열지 않을 때만 산화한다.
package org.domi.furnace.server.block.types;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.BlockLevel;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.RandomSource;
import org.domi.furnace.server.world.ChestBlockEntity;

@VanillaPort("net.minecraft.world.level.block.WeatheringCopperChestBlock")
public class WeatheringCopperChestBlock extends CopperChestBlock {

    public WeatheringCopperChestBlock(int block) { super(block); }

    @Override
    public boolean isWaxed() { return false; }

    @Override
    public boolean isRandomlyTicking(int state) { return WeatheringCopper.hasNext(block); }

    @Override
    public void randomTick(int state, BlockLevel level, Pos pos, RandomSource random) {
        if (!isRightChest(state) && level.getBlockEntity(pos) instanceof ChestBlockEntity chest && chest.openCount == 0) {
            WeatheringCopper.randomTick(state, level, pos, random);
        }
    }
}
