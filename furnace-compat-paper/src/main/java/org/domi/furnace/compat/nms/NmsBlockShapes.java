package org.domi.furnace.compat.nms;

import net.minecraft.core.BlockPos;
import org.domi.furnace.compat.nms.link.LinkTarget;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 블록 클래스의 {@code getShape}·{@code getCollisionShape}: Paper 는 상태 속성으로 고른 정적 모양 표를 읽는다. 그 표는 shim 에 없어 상태가 가진 서버 모양
 * (바닐라에서 뽑은 상자들)을 돌려준다 — {@code state.getShape(level, pos)} 와 같은 값이다.
 */
public final class NmsBlockShapes {

    private NmsBlockShapes() {}

    @LinkTarget(check = "api")
    public static VoxelShape outline(Block block, BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getShape(level, pos);
    }

    @LinkTarget(check = "api")
    public static VoxelShape collision(Block block, BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getCollisionShape(level, pos);
    }
}
