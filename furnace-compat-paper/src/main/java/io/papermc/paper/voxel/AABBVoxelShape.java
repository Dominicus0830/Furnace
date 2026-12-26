package io.papermc.paper.voxel;

import it.unimi.dsi.fastutil.doubles.DoubleArrayList;
import it.unimi.dsi.fastutil.doubles.DoubleList;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Paper 의 상자 하나로 된 모양({@code Shapes.block()}·{@code Shapes.create} 가 준다). 상자와 좌표 목록만 여기 있고, 상자로 바로 답하는 연산(bounds·move·collide·
 * intersects …)은 전체 껍데기가 Paper 몸통을 이 클래스에 합친다(BodyCopies.PAPER_PURE). 껍데기가 있을 때만 만든다.
 */
public final class AABBVoxelShape extends VoxelShape {

    public final AABB aabb;
    private DoubleList cachedListX;
    private DoubleList cachedListY;
    private DoubleList cachedListZ;

    public AABBVoxelShape(AABB aabb) {
        super(Shapes.getFullUnoptimisedCube().shape);
        this.aabb = aabb;
    }

    @Override
    public boolean isEmpty() { return io.papermc.paper.util.CollisionUtil.isEmpty(aabb); }

    @Override
    protected DoubleList getCoords(Direction.Axis axis) {
        switch (axis.ordinal()) {
            case 0 -> { return cachedListX == null ? cachedListX = DoubleArrayList.wrap(new double[] {aabb.minX, aabb.maxX}) : cachedListX; }
            case 1 -> { return cachedListY == null ? cachedListY = DoubleArrayList.wrap(new double[] {aabb.minY, aabb.maxY}) : cachedListY; }
            case 2 -> { return cachedListZ == null ? cachedListZ = DoubleArrayList.wrap(new double[] {aabb.minZ, aabb.maxZ}) : cachedListZ; }
            default -> throw new IllegalStateException("Unknown axis requested");
        }
    }
}
