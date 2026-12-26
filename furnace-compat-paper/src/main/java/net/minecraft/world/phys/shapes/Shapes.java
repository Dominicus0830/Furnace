package net.minecraft.world.phys.shapes;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/**
 * 모양 도우미(Mojang 이름 shim, N2b-6 · 모양 격자 2026-12-05) — 빈 모양·꽉 찬 블록 상수. 전체 껍데기 jar 가 실리면 상수는 바닐라 격자 모양이고
 * 연산(create·box·or·join …)은 생성기가 Paper jar 몸통을 이 클래스에 합친다. 축소 빌드는 상자 목록 모양 상수만.
 */
public final class Shapes {

    // 바닐라와 같은 이름(합친 바닐라 몸통이 읽는다)
    private static final VoxelShape BLOCK;
    private static final VoxelShape EMPTY;
    /** Paper: 상자 하나로 들고 있는 꽉 찬 블록 모양({@link #block()} 이 준다). 껍데기 없는 축소 빌드에는 없다. */
    public static final io.papermc.paper.voxel.AABBVoxelShape BLOCK_OPTIMISED;

    static {
        if (org.domi.furnace.compat.nms.NmsShellRefCheck.shellsLoaded()) {
            BLOCK = furnaceVanilla(true);
            EMPTY = furnaceVanilla(false);
            BLOCK_OPTIMISED = new io.papermc.paper.voxel.AABBVoxelShape(new net.minecraft.world.phys.AABB(0.0, 0.0, 0.0, 1.0, 1.0, 1.0));
        } else {
            BLOCK = VoxelShape.furnaceOf(new double[] {0, 0, 0, 1, 1, 1});
            EMPTY = VoxelShape.furnaceOf(new double[0]);
            BLOCK_OPTIMISED = null;
        }
    }

    public Shapes() {}

    public static VoxelShape empty() { return EMPTY; }

    public static VoxelShape block() { return BLOCK_OPTIMISED != null ? BLOCK_OPTIMISED : BLOCK; }

    /** Paper: 격자로 된 바닐라 꽉 찬 블록 모양. */
    public static VoxelShape getFullUnoptimisedCube() { return BLOCK; }

    /** 바닐라 isShapeFullBlock: 모양이 한 칸 블록 전체를 덮는가. */
    public static boolean furnaceIsFullBlock(VoxelShape shape) { return shape.furnaceIsFullBlock(); }

    /**
     * 껍데기가 있을 때 Shapes 정적 초기화와 같은 상수: BLOCK = 1×1×1 격자 칸 하나를 채운 CubeVoxelShape, EMPTY = 0×0×0 격자와 좌표 [0] 의
     * ArrayVoxelShape. 격자 클래스는 전체 껍데기에만 있어(손 코드가 이름으로 짓지 못한다 — 틀은 생성자를 갖지 않는다) 같은 꾸러미 조회로 생성자를 부른다.
     */
    private static VoxelShape furnaceVanilla(boolean block) {
        try {
            var lk = MethodHandles.lookup();
            ClassLoader cl = Shapes.class.getClassLoader();
            Class<?> discrete = Class.forName("net.minecraft.world.phys.shapes.DiscreteVoxelShape", false, cl);
            Class<?> bitSet = Class.forName("net.minecraft.world.phys.shapes.BitSetDiscreteVoxelShape", false, cl);
            MethodType iii = MethodType.methodType(void.class, int.class, int.class, int.class);
            int n = block ? 1 : 0;
            Object d = lk.findConstructor(bitSet, iii).invoke(n, n, n);
            if (block) {
                lk.findVirtual(discrete, "fill", iii).invoke(d, 0, 0, 0);
                Class<?> cube = Class.forName("net.minecraft.world.phys.shapes.CubeVoxelShape", false, cl);
                return (VoxelShape) lk.findConstructor(cube, MethodType.methodType(void.class, discrete)).invoke(d);
            }
            Class<?> array = Class.forName("net.minecraft.world.phys.shapes.ArrayVoxelShape", false, cl);
            Class<?> dl = it.unimi.dsi.fastutil.doubles.DoubleList.class;
            return (VoxelShape) lk.findConstructor(array, MethodType.methodType(void.class, discrete, dl, dl, dl)).invoke(d,
                    new it.unimi.dsi.fastutil.doubles.DoubleArrayList(new double[] {0.0}), new it.unimi.dsi.fastutil.doubles.DoubleArrayList(new double[] {0.0}),
                    new it.unimi.dsi.fastutil.doubles.DoubleArrayList(new double[] {0.0}));
        } catch (Throwable t) {
            throw new ExceptionInInitializerError(t);
        }
    }
}
