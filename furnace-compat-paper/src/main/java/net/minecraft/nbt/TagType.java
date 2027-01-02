package net.minecraft.nbt;

/**
 * NBT 태그 종류(Mojang 이름 shim). 바닐라와 같은 이름·표시 이름 와 이진 읽기({@code load}, NMS shim 5e-3)·
 * 건너뛰기({@code skip})를 둔다 — 방문자({@code parse})는 껍데기 멤버다. 각 태그 클래스의 {@code TYPE} 이 그 클래스 안의
 * 익명 클래스라는 점도 바닐라와 같다: ProtocolLib {@code NbtFactory} 가 {@code TagTypes.getType(번호).getClass().getEnclosingClass()} 로
 * 태그 클래스를 찾는다(2026-11-14 ProtocolLib 점검).
 */
public interface TagType<T extends Tag> {

    String getName();

    String getPrettyName();

    /** 바닐라: 이 종류의 몸통을 읽는다(쓴 바이트·깊이는 {@code accounter} 가 센다). */
    @SuppressWarnings("unchecked")
    default T load(java.io.DataInput input, NbtAccounter accounter) throws java.io.IOException {
        return (T) NbtBinary.load(TagTypes.idOf(this), input, accounter);
    }

    /** 바닐라: 이 종류의 몸통 하나를 만들지 않고 지나간다. */
    default void skip(java.io.DataInput input, NbtAccounter accounter) throws java.io.IOException {
        NbtBinary.skip(TagTypes.idOf(this), input, accounter);
    }

    /** 바닐라: 몸통 count 개를 지나간다(리스트의 원소들). 길이가 정해진 종류는 한 번에 건너뛴다. */
    default void skip(java.io.DataInput input, int count, NbtAccounter accounter) throws java.io.IOException {
        NbtBinary.skip(TagTypes.idOf(this), input, count, accounter);
    }

    /** 모르는 번호의 종류(바닐라와 같은 이름: INVALID[n], UNKNOWN_n). */
    static TagType<EndTag> createInvalid(int id) {
        return new TagType<>() {
            @Override public String getName() { return "INVALID[" + id + "]"; }
            @Override public String getPrettyName() { return "UNKNOWN_" + id; }
            @Override public EndTag load(java.io.DataInput input, NbtAccounter accounter) throws java.io.IOException {
                throw new java.io.IOException("Invalid tag id: " + id);
            }
            @Override public void skip(java.io.DataInput input, NbtAccounter accounter) throws java.io.IOException {
                throw new java.io.IOException("Invalid tag id: " + id);
            }
            @Override public void skip(java.io.DataInput input, int count, NbtAccounter accounter) throws java.io.IOException {
                throw new java.io.IOException("Invalid tag id: " + id);
            }
        };
    }

    /** 몸통 길이가 정해진 종류. */
    interface StaticSize<T extends Tag> extends TagType<T> {
        int size();
    }

    /** 몸통 길이가 값마다 다른 종류. */
    interface VariableSize<T extends Tag> extends TagType<T> {}
}
