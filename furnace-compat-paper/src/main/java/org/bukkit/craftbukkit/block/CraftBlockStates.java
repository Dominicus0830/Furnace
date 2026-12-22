package org.bukkit.craftbukkit.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelAccessor;

/**
 * Paper CraftBlockStates 의 상태 사본 만들기(12-05). NMS 블록 몸통(Paper 몸통 복사)과 이벤트 공장이 칸의 BlockState 사본을 얻는 길이다.
 * 사본은 {@link CraftBlock#getState()} 와 같은 것(블록 엔티티가 있으면 그 종류의 상태)이고, 바꿔 넣을 때 쓸 플래그만 더 든다.
 * 서버 월드(Level)만 받는다 — 월드 생성 영역은 {@link CraftBlock#at} 처럼 UnsupportedNmsCall.
 */
public final class CraftBlockStates {

    private CraftBlockStates() {}

    /** Paper: 플래그 3(이웃 알림 + 클라 보내기)의 사본. */
    public static CraftBlockState getBlockState(LevelAccessor world, BlockPos pos) { return getBlockState(world, pos, 3); }

    /** Paper: 그 칸의 사본, update 때 쓸 플래그는 flag. */
    public static CraftBlockState getBlockState(LevelAccessor world, BlockPos pos, int flag) {
        CraftBlockState s = (CraftBlockState) CraftBlock.at(world, pos).getState();
        s.setFlag(flag);
        return s;
    }

    /** Paper: 그 블록의 사본(getState 와 같다). */
    public static org.bukkit.block.BlockState getBlockState(org.bukkit.block.Block block) { return block.getState(); }

    /** Paper: 놓이지 않은 상태 + 블록 엔티티 NBT(없으면 null). 블록 엔티티가 있는 종류면 NBT 를 사본에 싣는다. */
    public static org.bukkit.block.BlockState getBlockState(net.minecraft.core.RegistryAccess registry, net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState state, net.minecraft.nbt.CompoundTag tag) {
        java.util.Objects.requireNonNull(pos, "blockPosition is null");
        java.util.Objects.requireNonNull(state, "blockData is null");
        // 놓이지 않은 상태지만 칸은 넘긴 그대로다(Paper)
        org.bukkit.block.BlockState out = org.domi.furnace.compat.paper.CompatBlockStates.create(null, new org.domi.furnace.api.world.BlockPos(pos.getX(), pos.getY(), pos.getZ()),
                org.bukkit.craftbukkit.block.data.CraftBlockData.fromData(state));
        if (tag != null && out instanceof CraftBlockEntityState e) e.furnaceLoadNbt((org.domi.furnace.api.nbt.NbtCompound) net.minecraft.nbt.NbtBridge.toFurnace(tag));
        return out;
    }

    public static org.bukkit.block.BlockState getBlockState(net.minecraft.world.level.LevelReader world, net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState state, net.minecraft.nbt.CompoundTag tag) {
        return getBlockState(world.registryAccess(), pos, state, tag);
    }

    public static org.bukkit.block.BlockState getBlockState(net.minecraft.world.level.block.state.BlockState state, net.minecraft.nbt.CompoundTag tag) {
        return getBlockState((net.minecraft.core.RegistryAccess) net.minecraft.core.RegistryAccess.SERVER, net.minecraft.core.BlockPos.ZERO, state, tag);
    }

    public static org.bukkit.block.BlockState getBlockState(net.minecraft.core.RegistryAccess registry, net.minecraft.core.BlockPos pos, org.bukkit.Material material, net.minecraft.nbt.CompoundTag tag) {
        java.util.Objects.requireNonNull(material, "material is null");
        return getBlockState(registry, pos, ((org.bukkit.craftbukkit.block.data.CraftBlockData) org.bukkit.craftbukkit.block.data.CraftBlockData.newData(material, null)).getState(), tag);
    }

    public static org.bukkit.block.BlockState getBlockState(net.minecraft.world.level.LevelReader world, net.minecraft.core.BlockPos pos, org.bukkit.Material material, net.minecraft.nbt.CompoundTag tag) {
        return getBlockState(world.registryAccess(), pos, material, tag);
    }

    public static org.bukkit.block.BlockState getBlockState(net.minecraft.core.BlockPos pos, org.bukkit.Material material, net.minecraft.nbt.CompoundTag tag) {
        return getBlockState((net.minecraft.core.RegistryAccess) net.minecraft.core.RegistryAccess.SERVER, pos, material, tag);
    }
}
