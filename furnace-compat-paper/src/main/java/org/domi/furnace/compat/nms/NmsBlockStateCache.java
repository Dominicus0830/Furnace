package org.domi.furnace.compat.nms;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 블록 상태 shim 의 가림·하늘빛 캐시 값 도우미(2026-12-20): 손 껍데기는 얇은 껍데기로 컴파일돼 Block 의 보호 메서드
 * (propagatesSkylightDown·getOcclusionShape)와 VoxelShape.getFaceShape 를 직접 부를 수 없어 실행 때 전체 껍데기(몸통 복사)의 메서드를 핸들로 찾는다.
 * 바닐라 initCache 처럼 한 번 물어 그 값을 상태에 둔다.
 */
public final class NmsBlockStateCache {

    private NmsBlockStateCache() {}

    private static final MethodHandle SKYLIGHT;
    private static final MethodHandle OCCLUSION;
    private static final MethodHandle FACE;

    static {
        try {
            var l = MethodHandles.lookup();
            var block = net.minecraft.world.level.block.state.BlockBehaviour.class;
            SKYLIGHT = MethodHandles.privateLookupIn(block, l).findVirtual(block, "propagatesSkylightDown",
                    MethodType.methodType(boolean.class, BlockState.class));
            OCCLUSION = MethodHandles.privateLookupIn(block, l).findVirtual(block, "getOcclusionShape",
                    MethodType.methodType(VoxelShape.class, BlockState.class));
            FACE = l.findVirtual(VoxelShape.class, "getFaceShape", MethodType.methodType(VoxelShape.class, Direction.class));
        } catch (ReflectiveOperationException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    /** 바닐라 initCache 의 propagatesSkylightDown: 블록에 물은 값. */
    public static boolean propagatesSkylightDown(BlockState state) {
        try { return (boolean) SKYLIGHT.invoke((Object) state.getBlock(), state); }
        catch (Throwable t) { throw rethrow(t); }
    }

    /** 바닐라 initCache 의 occlusionShape: 블록에 물은 가림 모양(가릴 수 있는 상태만 부른다). */
    public static VoxelShape occlusionShape(BlockState state) {
        try { return (VoxelShape) OCCLUSION.invoke((Object) state.getBlock(), state); }
        catch (Throwable t) { throw rethrow(t); }
    }

    /** 바닐라 initCache 의 occlusionShapesByFace: 여섯 면(Direction 서수 순). */
    public static VoxelShape[] faces(VoxelShape whole) {
        try {
            VoxelShape[] faces = new VoxelShape[6];
            for (Direction d : Direction.values()) faces[d.ordinal()] = (VoxelShape) FACE.invoke(whole, d);
            return faces;
        } catch (Throwable t) { throw rethrow(t); }
    }

    private static RuntimeException rethrow(Throwable t) {
        if (t instanceof RuntimeException r) throw r;
        if (t instanceof Error e) throw e;
        return new IllegalStateException(t);
    }
}
