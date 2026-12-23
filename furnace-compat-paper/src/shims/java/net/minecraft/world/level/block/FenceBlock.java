package net.minecraft.world.level.block;

/** 울타리. */
class FenceBlock {

    protected net.minecraft.world.phys.shapes.VoxelShape getOcclusionShape(net.minecraft.world.level.block.state.BlockState state,
            net.minecraft.world.level.BlockGetter level, net.minecraft.core.BlockPos pos) {
        return (net.minecraft.world.phys.shapes.VoxelShape) org.domi.furnace.compat.nms.NmsFenceShapes.occlusion(this, state);
    }
}
