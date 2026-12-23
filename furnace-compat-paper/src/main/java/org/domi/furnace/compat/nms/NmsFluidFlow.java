package org.domi.furnace.compat.nms;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;

/**
 * 유체의 흐름 방향·높이(바닐라 {@code FluidState.getFlow}·{@code getHeight}, 2026-12-23): 둘레 칸을 보는 Paper 몸통은 실행 때 껍데기에만 있어 손 코드가 핸들로 부른다.
 */
public final class NmsFluidFlow {

    private NmsFluidFlow() {}

    private static final MethodHandle FLOW = find("getFlow", Vec3.class), HEIGHT = find("getHeight", float.class);

    private static MethodHandle find(String name, Class<?> type) {
        try {
            return MethodHandles.lookup().findVirtual(FluidState.class, name, MethodType.methodType(type, BlockGetter.class, BlockPos.class));
        } catch (ReflectiveOperationException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    public static Vec3 flow(FluidState state, BlockGetter level, BlockPos pos) {
        try {
            return (Vec3) FLOW.invokeExact(state, level, pos);
        } catch (Throwable t) {
            throw rethrow(t);
        }
    }

    public static float height(FluidState state, BlockGetter level, BlockPos pos) {
        try {
            return (float) HEIGHT.invokeExact(state, level, pos);
        } catch (Throwable t) {
            throw rethrow(t);
        }
    }

    private static RuntimeException rethrow(Throwable t) {
        if (t instanceof RuntimeException e) return e;
        if (t instanceof Error e) throw e;
        return new IllegalStateException(t);
    }
}
