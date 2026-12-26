// 바닐라 DecoratedPotBlock: 장식 단지(facing·cracked·waterlogged). 아이템 한 종류를 담고(블록 엔티티), 깨는 도구로 부수면 금이 간다.
package org.domi.furnace.server.block.types;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockActor;
import org.domi.furnace.server.block.BlockLevel;
import org.domi.furnace.server.block.Dir;
import org.domi.furnace.server.block.PlaceContext;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.Prop;
import org.domi.furnace.server.block.entity.DecoratedPotBlockEntity;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.item.ItemTools;

@VanillaPort("net.minecraft.world.level.block.DecoratedPotBlock")
public class DecoratedPotBlock extends BaseEntityBlock {

    static final Prop FACING = B.prop("facing"), CRACKED = B.prop("cracked");

    public DecoratedPotBlock(int block) { super(block); }

    @Override
    public int updateShape(int state, int dir, int neighborState, BlockLevel level, Pos pos, Pos neighborPos) {
        B.tickWaterlogged(state, level, pos);
        return super.updateShape(state, dir, neighborState, level, pos, neighborPos);
    }

    @Override
    public int getStateForPlacement(PlaceContext ctx) {
        int s = FACING.with(defaultState(), Dir.NAME[ctx.horizontalDirection()]);
        return CRACKED.with(WATERLOGGED.with(s, B.waterAt(ctx)), false);
    }

    @Override
    public org.domi.furnace.server.block.entity.BlockEntity newBlockEntity(Pos pos, int state) { return new DecoratedPotBlockEntity(pos, state); }

    // getDrops 는 바닐라처럼 전리품 표(blocks/decorated_pot — 금 간 단지는 동적 항목 minecraft:sherds, 아니면 pot_decorations 복사)에 맡긴다.
    // 동적 항목은 ServerCore.blockDrops 가 LootParams.sherds 로 이어 준다(데이터 팩이 표를 고치면 그대로 따른다).

    @Override
    public int playerWillDestroy(BlockLevel level, Pos pos, int state, BlockActor player) {
        ItemStack tool = player.itemInHand(BlockActor.MAIN_HAND);
        int s = state;
        // 섬세한 손길 등 #prevents_decorated_pot_shattering 인챈트가 있으면 금 가지 않고 통째로 나온다
        if (B.holdsTag(tool, "minecraft:breaks_decorated_pots") && !ItemTools.hasEnchantment(tool, "minecraft:silk_touch")) {
            s = CRACKED.with(state, true);
            level.setBlock(pos, s, 4);
        }
        return super.playerWillDestroy(level, pos, s, player);
    }

}
