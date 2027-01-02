package net.minecraft.nbt;

/** TAG_Short 태그(불변). */
public record ShortTag(short value) implements NumericTag {

    public static final TagType<ShortTag> TYPE = new TagType.StaticSize<>() {
        @Override public String getName() { return "SHORT"; }
        @Override public String getPrettyName() { return "TAG_Short"; }
        @Override public int size() { return 2; }
    };

    private static final ShortTag[] CACHE = new ShortTag[1153];

    static {
        for (int i = 0; i < CACHE.length; i++) CACHE[i] = new ShortTag((short) (-128 + i));
    }

    /** -128~1024 는 공유 객체(바닐라). */
    public static ShortTag valueOf(short v) { return v >= -128 && v <= 1024 ? CACHE[(int) v + 128] : new ShortTag(v); }

    @Override
    public byte getId() { return 2; }

    @Override
    public TagType<ShortTag> getType() { return TYPE; }

    /** 바닐라: 메모리 크기 어림(NbtAccounter 가 쓰는 값과 같은 셈). */
    @Override
    public int sizeInBytes() { return 10; }

    @Override
    public ShortTag copy() { return this; }

    @Override
    public byte byteValue() { return (byte) value; }

    @Override
    public short shortValue() { return value; }

    @Override
    public int intValue() { return (int) value; }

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
