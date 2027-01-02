package net.minecraft.nbt;

/** TAG_Byte 태그(불변). */
public record ByteTag(byte value) implements NumericTag {

    public static final TagType<ByteTag> TYPE = new TagType.StaticSize<>() {
        @Override public String getName() { return "BYTE"; }
        @Override public String getPrettyName() { return "TAG_Byte"; }
        @Override public int size() { return 1; }
    };

    private static final ByteTag[] CACHE = new ByteTag[256];

    static {
        for (int i = 0; i < 256; i++) CACHE[i] = new ByteTag((byte) (i - 128));
    }

    public static final ByteTag ZERO = valueOf((byte) 0);
    public static final ByteTag ONE = valueOf((byte) 1);

    public static ByteTag valueOf(byte v) { return CACHE[128 + v]; }

    public static ByteTag valueOf(boolean v) { return v ? ONE : ZERO; }

    @Override
    public byte getId() { return 1; }

    @Override
    public TagType<ByteTag> getType() { return TYPE; }

    /** 바닐라: 메모리 크기 어림(NbtAccounter 가 쓰는 값과 같은 셈). */
    @Override
    public int sizeInBytes() { return 9; }

    @Override
    public ByteTag copy() { return this; }

    @Override
    public byte byteValue() { return value; }

    @Override
    public short shortValue() { return (short) value; }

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
