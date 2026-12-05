package org.domi.furnace.compat.nms;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 서버 상자 목록 ↔ 바닐라 모양 격자(2026-12-05). 껍데기가 실리면 VoxelShape·Shapes 연산 몸통은 생성기가 바닐라 jar 에서 옮겨 손 shim 에 합친 것이다
 * (BodyCopies.VANILLA_BODIED) — 손 코드는 그 멤버를 이름으로 부를 수 없어(손 shim 선언에 없다) 메서드 핸들로 잇는다. 껍데기가 있을 때만 쓴다.
 */
public final class NmsShapes {

    private NmsShapes() {}

    private static final class Ops {
        static final MethodHandle CREATE, OR, TO_AABBS;

        static {
            try {
                var lk = MethodHandles.publicLookup();
                MethodType d6 = MethodType.methodType(VoxelShape.class, double.class, double.class, double.class, double.class, double.class, double.class);
                CREATE = lk.findStatic(Shapes.class, "create", d6);
                OR = lk.findStatic(Shapes.class, "or", MethodType.methodType(VoxelShape.class, VoxelShape.class, VoxelShape.class));
                TO_AABBS = lk.findVirtual(VoxelShape.class, "toAabbs", MethodType.methodType(List.class));
            } catch (ReflectiveOperationException e) {
                throw new ExceptionInInitializerError(e);
            }
        }
    }

    /** 상자마다 minX,minY,minZ,maxX,maxY,maxZ. 없으면 Shapes.empty(), 아니면 바닐라 Shapes.create 를 차례로 Shapes.or(블록 모양을 지을 때와 같은 연산). */
    public static VoxelShape of(double[] boxes) {
        if (boxes.length % 6 != 0) throw new IllegalArgumentException("box coordinates come in sixes");
        if (boxes.length == 0) return Shapes.empty();
        try {
            VoxelShape s = null;
            for (int i = 0; i < boxes.length; i += 6) {
                VoxelShape b = (VoxelShape) Ops.CREATE.invokeExact(boxes[i], boxes[i + 1], boxes[i + 2], boxes[i + 3], boxes[i + 4], boxes[i + 5]);
                s = s == null ? b : (VoxelShape) Ops.OR.invokeExact(s, b);
            }
            return s;
        } catch (RuntimeException | Error e) {
            throw e;
        } catch (Throwable t) {
            throw new IllegalStateException(t);
        }
    }

    /** 바닐라 toAabbs 의 상자들(상자마다 minX,minY,minZ,maxX,maxY,maxZ). */
    public static double[] boxes(VoxelShape shape) {
        List<?> list;
        try {
            list = (List<?>) Ops.TO_AABBS.invokeExact(shape);
        } catch (RuntimeException | Error e) {
            throw e;
        } catch (Throwable t) {
            throw new IllegalStateException(t);
        }
        double[] out = new double[list.size() * 6];
        int i = 0;
        for (Object o : list) {
            AABB b = (AABB) o;
            out[i++] = b.min(Direction.Axis.X);
            out[i++] = b.min(Direction.Axis.Y);
            out[i++] = b.min(Direction.Axis.Z);
            out[i++] = b.max(Direction.Axis.X);
            out[i++] = b.max(Direction.Axis.Y);
            out[i++] = b.max(Direction.Axis.Z);
        }
        return out;
    }
}
