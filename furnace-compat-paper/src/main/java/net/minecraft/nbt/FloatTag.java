package net.minecraft.nbt;

/** TAG_Float 태그(불변). */
public record FloatTag(float value) implements NumericTag {

    public static final TagType<FloatTag> TYPE = new TagType.StaticSize<>() {
        @Override public String getName() { return "FLOAT"; }
        @Override public String getPrettyName() { return "TAG_Float"; }
        @Override public int size() { return 4; }
    };

    public static final FloatTag ZERO = new FloatTag(0.0F);

    public static FloatTag valueOf(float v) { return v == 0.0F ? ZERO : new FloatTag(v); }

    /** 바닐라 Mth.floor. */
    private static int floor(float v) {
        int i = (int) v;
        return v < i ? i - 1 : i;
    }

    @Override
    public byte getId() { return 5; }

    @Override
    public TagType<FloatTag> getType() { return TYPE; }

    /** 바닐라: 메모리 크기 어림(NbtAccounter 가 쓰는 값과 같은 셈). */
    @Override
    public int sizeInBytes() { return 12; }

    @Override
    public FloatTag copy() { return this; }

    @Override
    public byte byteValue() { return (byte) floor(value); }

    @Override
    public short shortValue() { return (short) floor(value); }

    @Override
    public int intValue() { return floor(value); }

    @Override
    public long longValue() { return (long) value; }

    @Override
    public float floatValue() { return value; }

    @Override
    public double doubleValue() { return value; }

    @Override
    public Number box() { return value; }

    @Override
    public String toString() { return org.domi.furnace.api.nbt.Snbt.write(NbtBridge.toFurnace(this)); }
}
