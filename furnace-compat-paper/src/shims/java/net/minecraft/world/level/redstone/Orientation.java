package net.minecraft.world.level.redstone;

import java.util.List;
import net.minecraft.core.Direction;

/**
 * 레드스톤 이웃 갱신의 방향(1.21.2~, 손으로 쓴 조각). 위·앞·옆 치우침으로 정해지는 48가지 값을 나눠 쓴다.
 * 번호는 서버 {@code block.Orientation} 과 같아 다리는 번호만 나른다({@code NmsNeighborUpdater.code}).
 */
class Orientation {

    private static final Orientation[] ORIENTATIONS = all();
    /** 바닐라: 번호 VarInt 하나. */
    public static final net.minecraft.network.codec.StreamCodec<io.netty.buffer.ByteBuf, Orientation> STREAM_CODEC =
            new net.minecraft.network.codec.StreamCodec<io.netty.buffer.ByteBuf, Orientation>() {
                @Override
                public Orientation decode(io.netty.buffer.ByteBuf buf) { return fromIndex(net.minecraft.network.VarInt.read(buf)); }

                @Override
                public void encode(io.netty.buffer.ByteBuf buf, Orientation o) { net.minecraft.network.VarInt.write(buf, o.getIndex()); }
            };

    private final Direction up, front, side;
    private final SideBias sideBias;
    private final int index;
    private final List<Direction> neighbors, horizontalNeighbors, verticalNeighbors;

    private Orientation(Direction up, Direction front, SideBias sideBias) {
        this.up = up;
        this.front = front;
        this.sideBias = sideBias;
        this.index = generateIndex(up, front, sideBias);
        Direction cross = Direction.getNearest(front.getUnitVec3i().cross(up.getUnitVec3i()), null);
        this.side = sideBias == SideBias.RIGHT ? cross : cross.getOpposite();
        this.horizontalNeighbors = List.of(front.getOpposite(), front, side, side.getOpposite());
        this.verticalNeighbors = List.of(up.getOpposite(), up);
        this.neighbors = java.util.stream.Stream.concat(horizontalNeighbors.stream(), verticalNeighbors.stream()).toList();
    }

    private static Orientation[] all() {
        Orientation[] all = new Orientation[48];
        for (Direction up : Direction.values()) for (Direction front : Direction.values()) {
            if (up.getAxis() == front.getAxis()) continue;
            for (SideBias bias : SideBias.values()) {
                Orientation o = new Orientation(up, front, bias);
                all[o.index] = o;
            }
        }
        return all;
    }

    public static Orientation of(Direction up, Direction front, SideBias sideBias) { return ORIENTATIONS[generateIndex(up, front, sideBias)]; }

    public static Orientation fromIndex(int index) { return ORIENTATIONS[index]; }

    public static Orientation random(net.minecraft.util.RandomSource random) { return ORIENTATIONS[random.nextInt(ORIENTATIONS.length)]; }

    /** 앞과 같은 축이면 앞이 옛 위(또는 그 반대)로 넘어간다. */
    public Orientation withUp(Direction dir) {
        return of(dir, dir == front ? up.getOpposite() : dir == front.getOpposite() ? up : front, sideBias);
    }

    /** 위와 같은 축이면 위가 옛 앞(또는 그 반대)으로 넘어간다. */
    public Orientation withFront(Direction dir) {
        return of(dir == up ? front.getOpposite() : dir == up.getOpposite() ? front : up, dir, sideBias);
    }

    public Orientation withFrontPreserveUp(Direction dir) { return dir.getAxis() == up.getAxis() ? this : withFront(dir); }

    public Orientation withFrontAdjustSideBias(Direction dir) {
        Orientation o = withFront(dir);
        return front == o.side ? o.withMirror() : o;
    }

    public Orientation withSideBias(SideBias bias) { return of(up, front, bias); }

    public Orientation withMirror() { return withSideBias(sideBias.getOpposite()); }

    public Direction getFront() { return front; }

    public Direction getUp() { return up; }

    public Direction getSide() { return side; }

    public SideBias getSideBias() { return sideBias; }

    /** 갱신 순서: 뒤, 앞, 옆, 옆 반대, 아래, 위. */
    public List<Direction> getDirections() { return neighbors; }

    public List<Direction> getHorizontalDirections() { return horizontalNeighbors; }

    public List<Direction> getVerticalDirections() { return verticalNeighbors; }

    public int getIndex() { return index; }

    @Override
    public String toString() { return "[up=" + up + ",front=" + front + ",sideBias=" + sideBias + "]"; }

    protected static int generateIndex(Direction up, Direction front, SideBias sideBias) {
        if (up.getAxis() == front.getAxis()) throw new IllegalStateException("Up-vector and front-vector can not be on the same axis");
        int first = up.getAxis() == Direction.Axis.Y ? (front.getAxis() == Direction.Axis.X ? 1 : 0) : (front.getAxis() == Direction.Axis.Y ? 1 : 0);
        return ((up.ordinal() << 2) + (first << 1 | front.getAxisDirection().ordinal()) << 1) + sideBias.ordinal();
    }

    public enum SideBias {
        LEFT("left"), RIGHT("right");

        private final String name;

        SideBias(String name) { this.name = name; }

        public SideBias getOpposite() { return this == LEFT ? RIGHT : LEFT; }

        @Override
        public String toString() { return name; }
    }
}
