package org.bukkit.craftbukkit.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;

/**
 * Paper CapturedBlockState(T-211): 레벨의 쓰기 기록({@code Level#captureTreeGeneration}·{@code captureBlockStates})이 칸마다 남기는 상태.
 * 만들 때 그 칸의 지금 블록으로 시작하고, 기록이 {@link #setData}·{@link #setFlag} 로 마지막 쓰기를 싣는다.
 * 나무가 놓은 벌집(bee_nest)을 월드에 반영하면 Paper 처럼 그 벌집에 벌 2~3 마리를 넣는다(레벨 난수).
 */
public final class CapturedBlockState extends CraftBlockState {

    private final boolean treeBlock;

    public CapturedBlockState(Block block, int flag, boolean treeBlock) {
        super(((org.bukkit.craftbukkit.CraftWorld) block.getWorld()).furnaceHandle().dimension(),
                new org.domi.furnace.api.world.BlockPos(block.getX(), block.getY(), block.getZ()), block.getBlockData());
        this.flag = flag;
        this.treeBlock = treeBlock;
    }

    @Override
    public boolean update(boolean force, boolean applyPhysics) {
        boolean result = super.update(force, applyPhysics);
        checkTreeBlockHack();
        return result;
    }

    /** Paper updatedTree: 레벨에 기록된 플래그로 쓴다(+ 벌 넣기). */
    private void updatedTree() {
        ((org.bukkit.craftbukkit.CraftWorld) getWorld()).getHandle().setBlock(getPosition(), getHandle(), getFlag());
        checkTreeBlockHack();
    }

    /** Paper: 나무가 놓은 벌집이면 벌 2~3 마리를 넣는다. 난수 차례는 마릿수, 그다음 벌마다 벌집에 있던 틱. */
    public void checkTreeBlockHack() {
        if (!treeBlock || getType() != Material.BEE_NEST) return;
        org.domi.furnace.compat.nms.NmsBeehive.fillFromTree(((org.bukkit.craftbukkit.CraftWorld) getWorld()).getHandle(), getPosition());
    }

    public static CapturedBlockState getBlockState(Level world, BlockPos pos, int flag) {
        return new CapturedBlockState(world.getWorld().getBlockAt(pos.getX(), pos.getY(), pos.getZ()), flag, false);
    }

    public static CapturedBlockState getTreeBlockState(Level world, BlockPos pos, int flag) {
        return new CapturedBlockState(world.getWorld().getBlockAt(pos.getX(), pos.getY(), pos.getZ()), flag, true);
    }

    public static void setBlockState(BlockState blockState) {
        if (blockState instanceof CapturedBlockState captured) captured.updatedTree();
        else blockState.update(true);
    }
}
