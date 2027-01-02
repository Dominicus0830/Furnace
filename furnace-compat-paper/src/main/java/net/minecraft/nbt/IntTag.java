package net.minecraft.nbt;

/** TAG_Int 태그(불변). */
public record IntTag(int value) implements NumericTag {

    public static final TagType<IntTag> TYPE = new TagType.StaticSize<>() {
        @Override public String getName() { return "INT"; }
        @Override public String getPrettyName() { return "TAG_Int"; }
        @Override public int size() { return 4; }
    };

    private static final IntTag[] CACHE = new IntTag[1153];

    static {
        for (int i = 0; i < CACHE.length; i++) CACHE[i] = new IntTag((-128 + i));
    }

    /** -128~1024 는 공유 객체(바닐라). */
    public static IntTag valueOf(int v) { return v >= -128 && v <= 1024 ? CACHE[(int) v + 128] : new IntTag(v); }

    @Override
    public byte getId() { return 3; }

    @Override
    public TagType<IntTag> getType() { return TYPE; }

    /** 바닐라: 메모리 크기 어림(NbtAccounter 가 쓰는 값과 같은 셈). */
    @Override
    public int sizeInBytes() { return 12; }

    @Override
    public IntTag copy() { return this; }

    @Override
    public byte byteValue() { return (byte) value; }

    @Override
    public short shortValue() { return (short) value; }

    @Override
    public int intValue() { return value; }

    @Override
    public long longValue() { return (long) value; }

    @Override
    public float floatValue() { return (float) value; }

    @Override
    public double doubleValue() { return (double) value; }

    @Override
    public Number box() { return value; }

    @Override
    public String toString() { return org.domi.furnace.api.nbt.Snbt.write(NbtBridge.toFurnace(this)); }
}
