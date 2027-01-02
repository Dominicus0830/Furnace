package net.minecraft.world.phys.shapes;

/**
 * 블록 모양(Mojang 이름 shim, N2b-6 · 모양 격자 2026-12-05).
 * 전체 껍데기 jar 가 실리면 바닐라 격자({@link #shape}) 모양이고, 연산 몸통(toAabbs·bounds·move·or·join …)은 생성기가 Paper jar 에서 옮겨 이 클래스에
 * 합친다(2026-12-23. 아래 캐시 필드는 그 몸통이 쓴다 — 하위 클래스의 생성자가 끝에 moonrise$initCache 로 채운다). 껍데기 없는 축소 빌드는 서버가
 * 바닐라에서 뽑은 상자 목록(겹치지 않는 최적화된 꼴)을 그대로 들고 isEmpty·꽉 찬 블록 판정만 한다.
 */
public abstract class VoxelShape {

    /** 바닐라 격자(Paper 는 public). 상자 목록 모양(축소 빌드)이면 null. */
    public final DiscreteVoxelShape shape;
    /** 바닐라 면 모양 캐시(getFaceShape). */
    private VoxelShape[] faces;
    // Paper 의 캐시 필드(이름·형식 그대로, 옮긴 몸통만 읽고 쓴다)
    private double offsetX;
    private double offsetY;
    private double offsetZ;
    private net.minecraft.world.phys.AABB singleAABBRepresentation;
    private double[] rootCoordinatesX;
    private double[] rootCoordinatesY;
    private double[] rootCoordinatesZ;
    private ca.spottedleaf.moonrise.patches.collisions.shape.CachedShapeData cachedShapeData;
    private boolean isEmpty;
    private ca.spottedleaf.moonrise.patches.collisions.shape.CachedToAABBs cachedToAABBs;
    private net.minecraft.world.phys.AABB cachedBounds;
    private Boolean isFullBlock;
    private Boolean occludesFullBlock;
    private ca.spottedleaf.moonrise.patches.collisions.shape.MergedORCache[] mergedORCache;
    private VoxelShape[] faceShapeClampedCache;
    /** 축소 빌드의 상자 목록(상자마다 minX,minY,minZ,maxX,maxY,maxZ). 격자 모양이면 null. */
    private final double[] furnaceBoxList;

    /** 바닐라 생성자. */
    protected VoxelShape(DiscreteVoxelShape shape) {
        this.shape = shape;
        this.furnaceBoxList = null;
    }

    VoxelShape(double[] boxes) {
        this.shape = null;
        this.furnaceBoxList = boxes;
    }

    /** 바닐라 getCoords(축의 경계 좌표 목록, Paper 는 public). 격자 모양의 하위 클래스(바닐라 몸통)가 채운다. */
    public abstract it.unimi.dsi.fastutil.doubles.DoubleList getCoords(net.minecraft.core.Direction.Axis axis);

    /** 바닐라 isEmpty(격자가 비었는가). */
    public boolean isEmpty() { return furnaceBoxList != null ? furnaceBoxList.length == 0 : shape.isEmpty(); }

    /**
     * 호환 모듈 전용 — 상자 목록(바닐라 toAabbs 꼴, 복사본). 빈 모양은 격자를 훑지 않는다: 면에 닿지 않는 모양의 면({@code getFaceShape})은 격자 밖 칸(-1)을 가리키는 빈 조각이라
     * 훑으면 바닐라 격자도 던진다(바닐라는 비었는지를 먼저 본다).
     */
    public double[] furnaceBoxes() {
        if (furnaceBoxList != null) return furnaceBoxList.clone();
        return isEmpty() ? new double[0] : org.domi.furnace.compat.nms.NmsShapes.boxes(this);
    }

    /** 호환 모듈 전용 — 상자 부피 합이 1 이고 모두 [0,1] 안이면 꽉 찬 블록(상자가 겹치지 않는 꼴에서 바닐라 isShapeFullBlock 과 같다). */
    boolean furnaceIsFullBlock() {
        double[] boxes = furnaceBoxes();
        if (boxes.length == 0) return false;
        double volume = 0;
        for (int i = 0; i < boxes.length; i += 6) {
            for (int k = 0; k < 3; k++) if (boxes[i + k] < 0 || boxes[i + 3 + k] > 1) return false;
            volume += (boxes[i + 3] - boxes[i]) * (boxes[i + 4] - boxes[i + 1]) * (boxes[i + 5] - boxes[i + 2]);
        }
        return Math.abs(volume - 1.0) < 1.0E-9;
    }

    /** 호환 모듈 전용 — 서버 상자 목록에서 만든다(껍데기가 있으면 바닐라 격자, 없으면 상자 목록 모양). */
    public static VoxelShape furnaceOf(double[] boxes) {
        if (org.domi.furnace.compat.nms.NmsShellRefCheck.shellsLoaded()) return org.domi.furnace.compat.nms.NmsShapes.of(boxes);
        return new FurnaceBoxShape(boxes);
    }
}
