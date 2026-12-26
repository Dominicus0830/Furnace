package net.minecraft.world.phys.shapes;

/**
 * 껍데기 없는 축소 빌드의 상자 목록 모양. 이름 있는 클래스로 둔 까닭: VoxelShape 안의 이름 없는 클래스로 두면 Paper 의 VoxelShape$1 자리를 가려
 * 그것을 만드는 Paper 몸통이 옮겨지지 않는다.
 */
final class FurnaceBoxShape extends VoxelShape {

    FurnaceBoxShape(double[] boxes) { super(boxes); }

    @Override
    protected it.unimi.dsi.fastutil.doubles.DoubleList getCoords(net.minecraft.core.Direction.Axis axis) {
        throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("VoxelShape#getCoords", "box-list shape without full shells");
    }
}
