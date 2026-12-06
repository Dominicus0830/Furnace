package net.minecraft.world.phys;

/**
 * 축 정렬 상자(Mojang 이름 shim). 손 코드가 서버 값(엔티티 충돌 상자)을 이 형식으로 돌려줄 수 있게 필드·기본 생성자와 축별 최소·최대(NmsShapes 가 읽는다)만 둔다(바닐라 1.21.1 그대로 —
 * 최소·최대를 축마다 정렬). 나머지 메서드는 전체 껍데기 빌드가 Paper 몸통 복사로 채운다.
 */
public class AABB {
    public final double minX;
    public final double minY;
    public final double minZ;
    public final double maxX;
    public final double maxY;
    public final double maxZ;

    public AABB(double x1, double y1, double z1, double x2, double y2, double z2) {
        this.minX = Math.min(x1, x2);
        this.minY = Math.min(y1, y2);
        this.minZ = Math.min(z1, z2);
        this.maxX = Math.max(x1, x2);
        this.maxY = Math.max(y1, y2);
        this.maxZ = Math.max(z1, z2);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof AABB a)) return false;
        return Double.compare(a.minX, minX) == 0 && Double.compare(a.minY, minY) == 0 && Double.compare(a.minZ, minZ) == 0
                && Double.compare(a.maxX, maxX) == 0 && Double.compare(a.maxY, maxY) == 0 && Double.compare(a.maxZ, maxZ) == 0;
    }

    @Override
    public int hashCode() {
        long l = Double.doubleToLongBits(minX);
        int i = (int) (l ^ l >>> 32);
        l = Double.doubleToLongBits(minY);
        i = 31 * i + (int) (l ^ l >>> 32);
        l = Double.doubleToLongBits(minZ);
        i = 31 * i + (int) (l ^ l >>> 32);
        l = Double.doubleToLongBits(maxX);
        i = 31 * i + (int) (l ^ l >>> 32);
        l = Double.doubleToLongBits(maxY);
        i = 31 * i + (int) (l ^ l >>> 32);
        l = Double.doubleToLongBits(maxZ);
        return 31 * i + (int) (l ^ l >>> 32);
    }

    /** 바닐라 min(축): 그 축의 최소. */
    public double min(net.minecraft.core.Direction.Axis axis) { return axis.choose(minX, minY, minZ); }

    /** 바닐라 max(축): 그 축의 최대. */
    public double max(net.minecraft.core.Direction.Axis axis) { return axis.choose(maxX, maxY, maxZ); }

    @Override
    public String toString() { return "AABB[" + minX + ", " + minY + ", " + minZ + "] -> [" + maxX + ", " + maxY + ", " + maxZ + "]"; }
}
