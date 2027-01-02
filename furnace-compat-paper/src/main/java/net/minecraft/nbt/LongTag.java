package net.minecraft.nbt;

/** TAG_Long 태그(불변). */
public record LongTag(long value) implements NumericTag {

    public static final TagType<LongTag> TYPE = new TagType.StaticSize<>() {
        @Override public String getName() { return "LONG"; }
        @Override public String getPrettyName() { return "TAG_Long"; }
        @Override public int size() { return 8; }
    };

    private static final LongTag[] CACHE = new LongTag[1153];

    static {
        for (int i = 0; i < CACHE.length; i++) CACHE[i] = new LongTag((-128 + i));
    }

    /** -128~1024 는 공유 객체(바닐라). */
    public static LongTag valueOf(long v) { return v >= -128 && v <= 1024 ? CACHE[(int) v + 128] : new LongTag(v); }

    @Override
    public byte getId() { return 4; }

    @Override
    public TagType<LongTag> getType() { return TYPE; }

    /** 바닐라: 메모리 크기 어림(NbtAccounter 가 쓰는 값과 같은 셈). */
    @Override
    public int sizeInBytes() { return 16; }

    @Override
    public LongTag copy() { return this; }

    @Override
    public byte byteValue() { return (byte) value; }

    @Override
    public short shortValue() { return (short) value; }

    @Override
    public int intValue() { return (int) value; }

    @Override
    public long longValue() { return value; }

    @Override
    public float floatValue() { return (float) value; }

    @Override
    public double doubleValue() { return (double) value; }

    @Override
    public Number box() { return value; }

    @Override
    public String toString() { return org.domi.furnace.api.nbt.Snbt.write(NbtBridge.toFurnace(this)); }
}
