// 바닐라 WeatheringCopperGolemStatueBlock: 산화하는 조각상. 산화 안 된 것에 도끼를 쓰면 골렘이 되살아난다.
package org.domi.furnace.server.block.types;

import org.domi.furnace.api.event.entity.CreatureSpawnEvent;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockActor;
import org.domi.furnace.server.block.BlockBreaking;
import org.domi.furnace.server.block.BlockLevel;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Hit;
import org.domi.furnace.server.block.InteractionResult;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.RandomSource;
import org.domi.furnace.server.block.entity.CopperGolemStatueBlockEntity;
import org.domi.furnace.server.entity.CopperGolem;
import org.domi.furnace.server.entity.ItemStack;

@VanillaPort("net.minecraft.world.level.block.WeatheringCopperGolemStatueBlock")
public class WeatheringCopperGolemStatueBlock extends CopperGolemStatueBlock {

    public WeatheringCopperGolemStatueBlock(int block) { super(block); }

    @Override
    public boolean isRandomlyTicking(int state) { return WeatheringCopper.hasNext(block); }

    @Override
    public void randomTick(int state, BlockLevel level, Pos pos, RandomSource random) { WeatheringCopper.randomTick(state, level, pos, random); }

    @Override
    public InteractionResult useItemOn(ItemStack stack, int state, BlockLevel level, Pos pos, BlockActor player, int hand, Hit hit) {
        if (!(level.getBlockEntity(pos) instanceof CopperGolemStatueBlockEntity be)) return InteractionResult.PASS;
        if (stack.isEmpty() || !B.holdsTag(stack, "minecraft:axes")) {
            if (B.holds(stack, "minecraft:honeycomb")) return InteractionResult.PASS;
            return updatePose(level, state, pos, player);
        }
        if (WeatheringCopper.age(block) != 0 || !(level instanceof ChunkLevel chunk)) return InteractionResult.PASS;
        CopperGolem golem = be.removeStatue(chunk, state);
        int after = B.fluidLeftover(state);
        if (!B.entityChange(level, player, pos, after)) return InteractionResult.PASS;   // Paper EntityChangeBlockEvent
        BlockBreaking.hurtAndBreak(chunk, player, hand, stack, 1);
        golem.spawnReason(CreatureSpawnEvent.SpawnReason.REANIMATE.name());
        chunk.addFreshEntity(golem);
        level.setBlock(pos, after, 3);
        return InteractionResult.SUCCESS;
    }
}
