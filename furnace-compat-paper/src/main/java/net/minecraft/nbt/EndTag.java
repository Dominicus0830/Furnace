package net.minecraft.nbt;

/** 끝 태그(빈 리스트의 원소 종류). */
public final class EndTag implements Tag {

    public static final TagType<EndTag> TYPE = new TagType.StaticSize<>() {
        @Override public String getName() { return "END"; }
        @Override public String getPrettyName() { return "TAG_End"; }
        @Override public int size() { return 0; }
    };

    public static final EndTag INSTANCE = new EndTag();

    private EndTag() {}

    @Override
    public byte getId() { return TAG_END; }

    @Override
    public TagType<EndTag> getType() { return TYPE; }

    /** 바닐라: 메모리 크기 어림(NbtAccounter 가 쓰는 값과 같은 셈). */
    @Override
    public int sizeInBytes() { return 8; }

    @Override
    public EndTag copy() { return this; }

    @Override
    public String toString() { return "END"; }
}
