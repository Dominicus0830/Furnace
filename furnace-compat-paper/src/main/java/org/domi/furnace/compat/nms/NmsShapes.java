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
 * 서버 상자 목록 ↔ 바닐라 모양 격자(2026-12-05). 껍데기가 실리면 VoxelShape·Shapes 연산 몸통은 생성기가 Paper jar 에서 옮겨 손 shim 에 합친 것이다(2026-12-23)
 * — 손 코드는 그 멤버를 이름으로 부를 수 없어(손 shim 선언에 없다) 메서드 핸들로 잇는다. 껍데기가 있을 때만 쓴다.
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

    /** 충돌 연산 — CollisionUtil 의 모양 판정·Shapes.join. 껍데기가 없으면 null 칸. */
    private static final class Collide {
        static final MethodHandle INTERSECTS, JOIN, BOX;
        static final Object ONLY_FIRST;

        static {
            MethodHandle intersects = null, join = null, box = null;
            Object onlyFirst = null;
            try {
                var lk = MethodHandles.publicLookup();
                intersects = lk.findStatic(ca.spottedleaf.moonrise.patches.collisions.CollisionUtil.class, "voxelShapeIntersectNoEmpty",
                        MethodType.methodType(boolean.class, VoxelShape.class, AABB.class));
                Class<?> op = Class.forName("net.minecraft.world.phys.shapes.BooleanOp", true, VoxelShape.class.getClassLoader());
                join = lk.findStatic(Shapes.class, "join", MethodType.methodType(VoxelShape.class, VoxelShape.class, VoxelShape.class, op))
                        .asType(MethodType.methodType(VoxelShape.class, VoxelShape.class, VoxelShape.class, Object.class));
                box = lk.findStatic(Shapes.class, "box", MethodType.methodType(VoxelShape.class, double.class, double.class, double.class, double.class,
                        double.class, double.class));
                onlyFirst = lk.findStaticGetter(op, "ONLY_FIRST", op).invoke();
            } catch (Throwable e) {
                // 껍데기 없음(축소 빌드) — 격자 연산 없음
            }
            INTERSECTS = intersects;
            JOIN = join;
            BOX = box;
            ONLY_FIRST = onlyFirst;
        }
    }

    /** Paper {@code CollisionUtil.voxelShapeIntersectNoEmpty}: 비지 않은 모양의 채운 칸이 상자와 세 축 모두 1e-7 넘게 겹치는가(격자 모양만). */
    public static boolean intersects(VoxelShape shape, AABB box) {
        if (shape.isEmpty()) return false;
        if (Collide.INTERSECTS == null || shape.shape == null) throw new UnsupportedNmsCall("CollisionUtil#voxelShapeIntersectNoEmpty", "needs the full shells (vanilla shape grid)");
        try {
            return (boolean) Collide.INTERSECTS.invokeExact(shape, box);
        } catch (RuntimeException | Error e) {
            throw e;
        } catch (Throwable t) {
            throw new IllegalStateException(t);
        }
    }

    /**
     * 바닐라 월드 보더 충돌 모양({@code BorderExtent#getCollisionShape}): {@code Shapes.join(INFINITY, box(floor(minX), -inf, floor(minZ), ceil(maxX), +inf, ceil(maxZ)), ONLY_FIRST)}.
     * 껍데기가 없으면 같은 영역의 상자 목록 모양(보더 바깥 네 판).
     */
    public static VoxelShape outsideBorder(double minX, double minZ, double maxX, double maxZ) {
        double x0 = Math.floor(minX), z0 = Math.floor(minZ), x1 = Math.ceil(maxX), z1 = Math.ceil(maxZ);
        double ni = Double.NEGATIVE_INFINITY, pi = Double.POSITIVE_INFINITY;
        if (Collide.JOIN == null) {
            return VoxelShape.furnaceOf(new double[] {ni, ni, ni, x0, pi, pi, x1, ni, ni, pi, pi, pi, x0, ni, ni, x1, pi, z0, x0, ni, z1, x1, pi, pi});
        }
        try {
            VoxelShape infinity = (VoxelShape) Collide.BOX.invokeExact(ni, ni, ni, pi, pi, pi);
            VoxelShape inside = (VoxelShape) Collide.BOX.invokeExact(x0, ni, z0, x1, pi, z1);
            return (VoxelShape) Collide.JOIN.invokeExact(infinity, inside, Collide.ONLY_FIRST);
        } catch (RuntimeException | Error e) {
            throw e;
        } catch (Throwable t) {
            throw new IllegalStateException(t);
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
