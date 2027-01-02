package net.minecraft.nbt;

/** TAG_Double 태그(불변). */
public record DoubleTag(double value) implements NumericTag {

    public static final TagType<DoubleTag> TYPE = new TagType.StaticSize<>() {
        @Override public String getName() { return "DOUBLE"; }
        @Override public String getPrettyName() { return "TAG_Double"; }
        @Override public int size() { return 8; }
    };

    public static final DoubleTag ZERO = new DoubleTag(0.0);

    public static DoubleTag valueOf(double v) { return v == 0.0 ? ZERO : new DoubleTag(v); }

    /** 바닐라 Mth.floor. */
    private static int floor(double v) {
        int i = (int) v;
        return v < i ? i - 1 : i;
    }

    @Override
    public byte getId() { return 6; }

    @Override
    public TagType<DoubleTag> getType() { return TYPE; }

    /** 바닐라: 메모리 크기 어림(NbtAccounter 가 쓰는 값과 같은 셈). */
    @Override
    public int sizeInBytes() { return 16; }

    @Override
    public DoubleTag copy() { return this; }

    @Override
    public byte byteValue() { return (byte) floor(value); }

    @Override
    public short shortValue() { return (short) floor(value); }

    @Override
    public int intValue() { return floor(value); }

    @Override
    public long longValue() { return (long) Math.floor(value); }

    @Override
    public float floatValue() { return (float) value; }

    @Override
    public double doubleValue() { return value; }

    @Override
    public Number box() { return value; }

    @Override
    public String toString() { return org.domi.furnace.api.nbt.Snbt.write(NbtBridge.toFurnace(this)); }
}
