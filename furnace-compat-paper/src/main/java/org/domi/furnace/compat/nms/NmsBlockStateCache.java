package org.domi.furnace.compat.nms;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 블록 상태 shim 의 캐시(BlockStateBase.Cache) 값 도우미(2026-12-20): 손 껍데기는 얇은 껍데기로 컴파일돼 Block 의 보호 메서드
 * (propagatesSkylightDown·getOcclusionShape)와 Shapes.getFaceShape 를 직접 부를 수 없어 실행 때 전체 껍데기(몸통 복사)의 메서드를 핸들로 찾는다.
 * 바닐라 Cache 생성자처럼 빈 세계(레벨 없음·원점)에서 한 번 물어 그 값을 상태에 둔다.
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
                    MethodType.methodType(boolean.class, BlockState.class, BlockGetter.class, BlockPos.class));
            OCCLUSION = MethodHandles.privateLookupIn(block, l).findVirtual(block, "getOcclusionShape",
                    MethodType.methodType(VoxelShape.class, BlockState.class, BlockGetter.class, BlockPos.class));
            var shapes = net.minecraft.world.phys.shapes.Shapes.class;
            FACE = l.findStatic(shapes, "getFaceShape", MethodType.methodType(VoxelShape.class, VoxelShape.class, Direction.class));
        } catch (ReflectiveOperationException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    /** 바닐라 Cache.propagatesSkylightDown: 블록에 빈 세계에서 물은 값. */
    public static boolean propagatesSkylightDown(BlockState state) {
        try { return (boolean) SKYLIGHT.invoke((Object) state.getBlock(), state, (BlockGetter) null, BlockPos.ZERO); }
        catch (Throwable t) { throw rethrow(t); }
    }

    /** 바닐라 Cache.occlusionShapes: 빈 세계 가림 모양의 여섯 면(Direction 서수 순). */
    public static VoxelShape[] occlusionFaces(BlockState state) {
        try {
            VoxelShape whole = (VoxelShape) OCCLUSION.invoke((Object) state.getBlock(), state, (BlockGetter) null, BlockPos.ZERO);
            VoxelShape[] faces = new VoxelShape[6];
            for (Direction d : Direction.values()) faces[d.ordinal()] = (VoxelShape) FACE.invoke(whole, d);
            return faces;
        } catch (Throwable t) { throw rethrow(t); }
    }

    /** 그 칸에 묻는 propagatesSkylightDown(캐시 없는 상태). */
    public static boolean propagatesSkylightDownAt(BlockState state, BlockGetter level, BlockPos pos) {
        try { return (boolean) SKYLIGHT.invoke((Object) state.getBlock(), state, level, pos); }
        catch (Throwable t) { throw rethrow(t); }
    }

    /** 그 칸에 묻는 getOcclusionShape. */
    public static VoxelShape occlusionShapeAt(BlockState state, BlockGetter level, BlockPos pos) {
        try { return (VoxelShape) OCCLUSION.invoke((Object) state.getBlock(), state, level, pos); }
        catch (Throwable t) { throw rethrow(t); }
    }

    /** 바닐라 Shapes.getFaceShape(그 칸 가림 모양, 면). */
    public static VoxelShape faceOf(VoxelShape whole, Direction d) {
        try { return (VoxelShape) FACE.invoke(whole, d); }
        catch (Throwable t) { throw rethrow(t); }
    }

    private static RuntimeException rethrow(Throwable t) {
        if (t instanceof RuntimeException r) throw r;
        if (t instanceof Error e) throw e;
        return new IllegalStateException(t);
    }
}
