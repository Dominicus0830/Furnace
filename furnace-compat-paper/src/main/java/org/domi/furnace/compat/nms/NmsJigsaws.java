package org.domi.furnace.compat.nms;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.JigsawBlockEntity;

/**
 * 필드 리다이렉트 대상(block-entity.spec, 2026-12-22): 직소 블록({@code name}·{@code target}·{@code pool}·{@code joint}·{@code finalState})과
 * 엔드 관문({@code age}·{@code teleportCooldown}·{@code exitPortal}·{@code exactTeleport})의 값 필드. 서버 블록 엔티티의 같은 값이고 월드 밖은 저장 꼴이다
 * ({@link NmsBlockEntityState}). 관문의 쿨다운만 저장되지 않아 월드 밖에서는 그 객체에 딸린 값이다(처음 0).
 */
public final class NmsJigsaws {

    private NmsJigsaws() {}

    private static final String J = "JigsawBlockEntity#", G = "EndGatewayBlockEntity#";

    public static ResourceLocation name(BlockEntity be) { return NmsBlockEntityState.name(be, J + "name", "name"); }

    public static void name(BlockEntity be, ResourceLocation v) { NmsBlockEntityState.name(be, J + "name", "name", required(v)); }

    public static ResourceLocation target(BlockEntity be) { return NmsBlockEntityState.name(be, J + "target", "target"); }

    public static void target(BlockEntity be, ResourceLocation v) { NmsBlockEntityState.name(be, J + "target", "target", required(v)); }

    public static ResourceKey<?> pool(BlockEntity be) {
        return ResourceKey.create(ResourceKey.createRegistryKey(new ResourceLocation("worldgen/template_pool")), NmsBlockEntityState.name(be, J + "pool", "pool"));
    }

    public static void pool(BlockEntity be, ResourceKey<?> v) { NmsBlockEntityState.name(be, J + "pool", "pool", required(v.location())); }

    public static JigsawBlockEntity.JointType joint(BlockEntity be) {
        return JigsawBlockEntity.JointType.valueOf(((String) NmsBlockEntityState.read(be, J + "joint", n -> n.getString("joint"))).toUpperCase(java.util.Locale.ROOT));
    }

    public static void joint(BlockEntity be, JigsawBlockEntity.JointType v) {
        NmsBlockEntityState.write(be, J + "joint", v.name(), n -> n.putString("joint", v.getSerializedName()));
    }

    public static String finalState(BlockEntity be) { return NmsBlockEntityState.text(be, J + "finalState", "final_state"); }

    public static void finalState(BlockEntity be, String v) { NmsBlockEntityState.text(be, J + "finalState", "final_state", required(v)); }

    /** 바닐라 필드에 null 을 넣으면 저장·갱신 때 터진다 — 서버에는 넣지 않는다. */
    private static <T> T required(T v) { return java.util.Objects.requireNonNull(v, "jigsaw value"); }

    public static long gatewayAge(BlockEntity be) { return (Long) NmsBlockEntityState.read(be, G + "age", n -> n.getLong("Age")); }

    public static void gatewayAge(BlockEntity be, long v) { NmsBlockEntityState.write(be, G + "age", v, n -> n.putLong("Age", v)); }

    public static int gatewayCooldown(BlockEntity be) { return (Integer) NmsBlockEntityState.unsaved(be, G + "teleportCooldown", 0); }

    public static void gatewayCooldown(BlockEntity be, int v) { NmsBlockEntityState.setUnsaved(be, G + "teleportCooldown", v); }

    public static BlockPos gatewayExit(BlockEntity be) {
        // 1.20.1 저장 꼴: ExitPortal = NbtUtils.writeBlockPos 의 {X, Y, Z}
        int[] a = (int[]) NmsBlockEntityState.read(be, G + "exitPortal", n -> {
            if (!(n.get("ExitPortal") instanceof org.domi.furnace.api.nbt.NbtCompound c)) return null;
            return new int[] {c.getInt("X"), c.getInt("Y"), c.getInt("Z")};
        });
        return a == null ? null : new BlockPos(a[0], a[1], a[2]);
    }

    public static void gatewayExit(BlockEntity be, BlockPos v) {
        int[] a = v == null ? null : new int[] {v.getX(), v.getY(), v.getZ()};
        NmsBlockEntityState.write(be, G + "exitPortal", a, n -> {
            if (a == null) n.remove("ExitPortal");
            else {
                org.domi.furnace.api.nbt.NbtCompound c = new org.domi.furnace.api.nbt.NbtCompound();
                c.putInt("X", a[0]);
                c.putInt("Y", a[1]);
                c.putInt("Z", a[2]);
                n.put("ExitPortal", c);
            }
        });
    }

    public static boolean gatewayExact(BlockEntity be) { return (Boolean) NmsBlockEntityState.read(be, G + "exactTeleport", n -> n.getBoolean("ExactTeleport")); }

    public static void gatewayExact(BlockEntity be, boolean v) { NmsBlockEntityState.write(be, G + "exactTeleport", v, n -> n.putBoolean("ExactTeleport", v)); }
}
